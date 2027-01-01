-- Spesa di casa 2.4: mantiene gli acquisti; nessun bucket foto.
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
  if length(i->>'category')>80 or (i->>'category') ~ '[<>[:cntrl:]]' or (i->>'unit') not in ('kg','l','pz') or (i->>'pricingUnit') not in ('pz','kg') then return false; end if;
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

create or replace function public.spesa_catalog_valid(p jsonb,k text)
returns boolean language plpgsql immutable set search_path=pg_catalog as $$
declare a jsonb; maxlen integer=case when k='store' then 200 else 80 end;
begin
 if k not in ('store','category') or jsonb_typeof(p)<>'object' or octet_length(p::text)>64000 then return false; end if;
 if p-array['id','name','aliases','updated','deleted']<>'{}'::jsonb or not(p ?& array['id','name','aliases','updated','deleted']) then return false; end if;
 if jsonb_typeof(p->'id')<>'string' or (p->>'id')!~'^[A-Za-z0-9._:-]{1,200}$' or jsonb_typeof(p->'name')<>'string' or length(btrim(p->>'name')) not between 1 and maxlen or (p->>'name')~'[<>[:cntrl:]]' then return false; end if;
 if jsonb_typeof(p->'deleted')<>'boolean' or jsonb_typeof(p->'updated')<>'string' or length(p->>'updated')>40 then return false; end if;
 if p->>'updated'<>'' then perform (p->>'updated')::timestamptz; end if;
 if jsonb_typeof(p->'aliases')<>'array' or jsonb_array_length(p->'aliases')>100 then return false; end if;
 for a in select value from jsonb_array_elements(p->'aliases') loop
  if jsonb_typeof(a)<>'string' or length(btrim(a#>>'{}')) not between 1 and maxlen or (a#>>'{}')~'[<>[:cntrl:]]' then return false; end if;
 end loop;
 return true;
exception when others then return false;
end; $$;

create table if not exists public.spesa_catalog (
 owner_id uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('store','category')),
 id text not null,
 payload jsonb not null,
 primary key(owner_id,kind,id),
 constraint spesa_catalog_only_labels check(public.spesa_catalog_valid(payload,kind)),
 constraint spesa_catalog_id_matches check(id=payload->>'id')
);
alter table public.spesa_catalog enable row level security;
alter table public.spesa_catalog force row level security;
revoke all on public.spesa_catalog from public,anon,authenticated;
grant select on public.spesa_catalog to authenticated;
drop policy if exists spesa_catalog_read_own on public.spesa_catalog;
create policy spesa_catalog_read_own on public.spesa_catalog for select to authenticated using(owner_id=(select auth.uid()));

create or replace function public.spesa_catalog_merge(a jsonb,b jsonb)
returns jsonb language plpgsql immutable set search_path=pg_catalog as $$
declare chosen jsonb; aliases jsonb;
begin
 chosen=case when (a->>'deleted')::boolean then a when (b->>'deleted')::boolean then b when b->>'updated'>a->>'updated' then b else a end;
 select coalesce(jsonb_agg(to_jsonb(label) order by label),'[]'::jsonb) into aliases from (
  select distinct v#>>'{}' label from jsonb_array_elements((a->'aliases')||(b->'aliases')||jsonb_build_array(a->>'name',b->>'name')) as x(v)
  where lower(btrim(v#>>'{}'))<>lower(btrim(chosen->>'name'))
 ) as names;
 return jsonb_set(chosen,'{aliases}',aliases);
end; $$;

create or replace function public.spesa_catalog_upsert(p_catalog jsonb)
returns integer language plpgsql security definer set search_path=pg_catalog as $$
declare uid uuid=auth.uid(); entry jsonb; r jsonb; k text; n integer=0;
begin
 if uid is null then raise exception 'Autenticazione richiesta' using errcode='42501'; end if;
 if p_catalog is null or jsonb_typeof(p_catalog)<>'array' or jsonb_array_length(p_catalog)>40 then raise exception 'Lotto catalogo non valido'; end if;
 for entry in select value from jsonb_array_elements(p_catalog) loop
  if jsonb_typeof(entry)<>'object' or entry-array['kind','payload']<>'{}'::jsonb or not(entry ?& array['kind','payload']) then raise exception 'Voce catalogo non valida'; end if;
  k=entry->>'kind';r=entry->'payload';
  if k is null or r is null or not public.spesa_catalog_valid(r,k) then raise exception 'Catalogo non valido'; end if;
  insert into public.spesa_catalog(owner_id,kind,id,payload) values(uid,k,r->>'id',r)
  on conflict(owner_id,kind,id) do update set payload=public.spesa_catalog_merge(public.spesa_catalog.payload,excluded.payload);
  n=n+1;
 end loop;
 return n;
end; $$;

create or replace function public.spesa_catalog_resolve(uid uuid,k text,label text)
returns text language plpgsql stable set search_path=pg_catalog as $$
declare r jsonb; target text=lower(regexp_replace(btrim(label),'\s+',' ','g'));
begin
 if coalesce(label,'')='' then return ''; end if;
 select payload into r from public.spesa_catalog where owner_id=uid and kind=k and not(payload->>'deleted')::boolean
  and lower(regexp_replace(btrim(payload->>'name'),'\s+',' ','g'))=target
  order by payload->>'updated' desc,id asc limit 1;
 if r is null then
  select payload into r from public.spesa_catalog where owner_id=uid and kind=k and (
   lower(regexp_replace(btrim(payload->>'name'),'\s+',' ','g'))=target or exists(select 1 from jsonb_array_elements_text(payload->'aliases') a where lower(regexp_replace(btrim(a),'\s+',' ','g'))=target))
   order by payload->>'updated' desc,id asc limit 1;
 end if;
 if r is null then return label; end if;
 if (r->>'deleted')::boolean then return case when k='category' then '' else label end; end if;
 return r->>'name';
end; $$;

create or replace function public.spesa_receipt_catalog(r jsonb,uid uuid)
returns jsonb language plpgsql stable set search_path=pg_catalog as $$
declare items jsonb=r->'items'; i integer;
begin
 r=jsonb_set(r,'{store}',to_jsonb(public.spesa_catalog_resolve(uid,'store',r->>'store')));
 if jsonb_array_length(items)>0 then
  for i in 0..jsonb_array_length(items)-1 loop
   items=jsonb_set(items,array[i::text,'category'],to_jsonb(public.spesa_catalog_resolve(uid,'category',items->i->>'category')));
  end loop;
 end if;
 return jsonb_set(r,'{items}',items);
end; $$;

-- Keep receipt edits independent from label renames; never change prices or names.
create or replace function public.spesa_upsert(p_receipts jsonb)
returns integer language plpgsql security definer set search_path=pg_catalog as $$
declare uid uuid=auth.uid(); r jsonb; n integer=0;
begin
 if uid is null then raise exception 'Autenticazione richiesta' using errcode='42501'; end if;
 if p_receipts is null or jsonb_typeof(p_receipts)<>'array' or jsonb_array_length(p_receipts)>40 then raise exception 'Lotto non valido'; end if;
 for r in select value from jsonb_array_elements(p_receipts) loop
  if not public.spesa_payload_valid(r) then raise exception 'Dati acquisto non validi'; end if;
  r=public.spesa_receipt_catalog(r,uid);
  insert into public.spesa_receipts(owner_id,id,payload) values(uid,r->>'id',r)
  on conflict(owner_id,id) do update set payload=public.spesa_receipt_catalog(public.spesa_merge(public.spesa_receipts.payload,excluded.payload),uid),updated_at=now()
   where public.spesa_receipts.payload is distinct from public.spesa_receipt_catalog(public.spesa_merge(public.spesa_receipts.payload,excluded.payload),uid);
  n=n+1;
 end loop;
 return n;
end; $$;
revoke all on function public.spesa_catalog_valid(jsonb,text) from public,anon,authenticated;
revoke all on function public.spesa_catalog_merge(jsonb,jsonb) from public,anon,authenticated;
revoke all on function public.spesa_catalog_resolve(uuid,text,text) from public,anon,authenticated;
revoke all on function public.spesa_receipt_catalog(jsonb,uuid) from public,anon,authenticated;
revoke all on function public.spesa_catalog_upsert(jsonb) from public,anon,authenticated;
grant execute on function public.spesa_catalog_upsert(jsonb) to authenticated;
revoke all on function public.spesa_upsert(jsonb) from public,anon,authenticated;
grant execute on function public.spesa_upsert(jsonb) to authenticated;
commit;
