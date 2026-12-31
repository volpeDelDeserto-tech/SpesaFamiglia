-- Spesa di casa 2.0. Eseguire nel SQL Editor del NUOVO progetto Supabase.
-- Idempotente: non cancella tabelle o dati. Nessun bucket Storage viene creato.
begin;

create or replace function public.spesa_payload_valid(p jsonb)
returns boolean language plpgsql immutable set search_path = pg_catalog as $$
declare i jsonb; k text; v numeric;
begin
 if jsonb_typeof(p) <> 'object' or octet_length(p::text)>2000000 then return false; end if;
 if p - array['id','store','date','created','updated','deleted','items'] <> '{}'::jsonb then return false; end if;
 if not (p ?& array['id','store','date','created','updated','deleted','items']) then return false; end if;
 if jsonb_typeof(p->'id')<>'string' or (p->>'id')!~'^[A-Za-z0-9._:-]{1,200}$' then return false; end if;
 if jsonb_typeof(p->'store')<>'string' or length(btrim(p->>'store')) not between 1 and 200 then return false; end if;
 if jsonb_typeof(p->'date')<>'string' or (p->>'date')!~'^\d{4}-\d{2}-\d{2}$' then return false; end if;
 perform (p->>'date')::date;
 if jsonb_typeof(p->'created')<>'string' or jsonb_typeof(p->'updated')<>'string' or length(p->>'created')>40 or length(p->>'updated')>40 or jsonb_typeof(p->'deleted')<>'boolean' then return false; end if;
 if jsonb_typeof(p->'items')<>'array' or jsonb_array_length(p->'items')>500 then return false; end if;
 for i in select value from jsonb_array_elements(p->'items') loop
  if jsonb_typeof(i)<>'object' or i-array['name','original','nickname','category','classified','metaUpdated','qty','price','unitPrice','size','unit','vat','pricingUnit','mixedPrices']<>'{}'::jsonb then return false; end if;
  if not (i ?& array['name','original','nickname','category','classified','metaUpdated','qty','price','unitPrice','size','unit','vat','pricingUnit','mixedPrices']) then return false; end if;
  foreach k in array array['name','original','nickname','category','metaUpdated','unit','pricingUnit'] loop
   if jsonb_typeof(i->k)<>'string' then return false; end if;
  end loop;
  if length(btrim(i->>'name')) not between 1 and 200 or length(i->>'original')>64000 or length(i->>'nickname')>120 or length(i->>'metaUpdated')>40 then return false; end if;
  if (i->>'category') not in ('','frutta','pasta','dolci','verdura','pulizia','carne','surgelati','pesce','bevande','latticini') or (i->>'unit') not in ('kg','l','pz') or (i->>'pricingUnit') not in ('pz','kg') then return false; end if;
  if jsonb_typeof(i->'classified')<>'boolean' or jsonb_typeof(i->'mixedPrices')<>'boolean' then return false; end if;
  foreach k in array array['qty','price','unitPrice','size'] loop
   if jsonb_typeof(i->k)<>'number' then return false; end if;
   v=(i->>k)::numeric;if v<0 or v>1000000000 then return false; end if;
  end loop;
  if (i->>'qty')::numeric<=0 then return false; end if;
  if i->>'pricingUnit'='kg' and ((i->>'size')::numeric<=0 or i->>'unit'<>'kg') then return false; end if;
  if i->'vat'<>'null'::jsonb then
   if jsonb_typeof(i->'vat')<>'number' or (i->>'vat')::numeric<0 or (i->>'vat')::numeric>100 then return false; end if;
  end if;
 end loop;
 return true;
exception when others then return false;
end; $$;

-- Stesse regole dell'archivio locale: eliminazioni prevalenti, dati dello
-- scontrino più recente, nomi brevi/categorie uniti in base a metaUpdated.
create or replace function public.spesa_merge(a jsonb,b jsonb)
returns jsonb language plpgsql immutable set search_path=pg_catalog as $$
declare chosen jsonb; source jsonb; target jsonb; original jsonb; sourceitems jsonb; items jsonb; j integer; k text;
begin
 if (a->>'deleted')::boolean then return a; end if;
 if (b->>'deleted')::boolean then return b; end if;
 chosen=case when coalesce(b->>'updated',b->>'created','')>coalesce(a->>'updated',a->>'created','') then b else a end;
 foreach source in array array[a,b] loop
  items=chosen->'items';sourceitems=source->'items';
  if least(jsonb_array_length(items),jsonb_array_length(sourceitems))>0 then
   for j in 0..least(jsonb_array_length(items),jsonb_array_length(sourceitems))-1 loop
    target=items->j;original=sourceitems->j;
    if target->>'name'=original->>'name' and (target->>'price')::numeric=(original->>'price')::numeric and (target->>'qty')::numeric=(original->>'qty')::numeric then
     if coalesce(original->>'metaUpdated','')>coalesce(target->>'metaUpdated','') or (not coalesce((target->>'classified')::boolean,false) and coalesce((original->>'classified')::boolean,false)) then
      foreach k in array array['nickname','category','classified','metaUpdated'] loop
       if original ? k then target=jsonb_set(target,array[k],original->k); end if;
      end loop;
      items=jsonb_set(items,array[j::text],target);
     end if;
    end if;
   end loop;
  end if;
  chosen=jsonb_set(chosen,'{items}',items);
 end loop;
 return chosen;
end; $$;

create table if not exists public.spesa_receipts (
 owner_id uuid not null references auth.users(id) on delete cascade,
 id text not null,
 payload jsonb not null,
 updated_at timestamptz not null default now(),
 primary key(owner_id,id),
 constraint spesa_only_purchase_data check (public.spesa_payload_valid(payload)),
 constraint spesa_payload_id check (id=payload->>'id')
);
alter table public.spesa_receipts enable row level security;
alter table public.spesa_receipts force row level security;
revoke all on public.spesa_receipts from public,anon,authenticated;
grant select on public.spesa_receipts to authenticated;
drop policy if exists spesa_read_own on public.spesa_receipts;
create policy spesa_read_own on public.spesa_receipts for select to authenticated using (owner_id=(select auth.uid()));

create or replace function public.spesa_upsert(p_receipts jsonb)
returns integer language plpgsql security definer set search_path=pg_catalog as $$
declare uid uuid=auth.uid(); r jsonb; n integer=0;
begin
 if uid is null then raise exception 'Autenticazione richiesta' using errcode='42501'; end if;
 if jsonb_typeof(p_receipts)<>'array' or jsonb_array_length(p_receipts)>40 then raise exception 'Lotto non valido'; end if;
 for r in select value from jsonb_array_elements(p_receipts) loop
  if not public.spesa_payload_valid(r) then raise exception 'Dati acquisto non validi: foto e campi estranei non sono ammessi'; end if;
  insert into public.spesa_receipts(owner_id,id,payload) values(uid,r->>'id',r)
  on conflict(owner_id,id) do update set payload=public.spesa_merge(public.spesa_receipts.payload,excluded.payload),updated_at=now()
  where public.spesa_receipts.payload is distinct from public.spesa_merge(public.spesa_receipts.payload,excluded.payload);
  n=n+1;
 end loop;
 return n;
end; $$;
revoke all on function public.spesa_payload_valid(jsonb) from public,anon,authenticated;
revoke all on function public.spesa_merge(jsonb,jsonb) from public,anon,authenticated;
revoke all on function public.spesa_upsert(jsonb) from public,anon,authenticated;
grant execute on function public.spesa_upsert(jsonb) to authenticated;
commit;
