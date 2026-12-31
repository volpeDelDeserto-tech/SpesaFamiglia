function computeSpendingStatistics(archive,options={}){
 const totals={totalCents:0,receiptCount:0,itemCount:0,uniqueProducts:0,averageCents:0,categories:[],stores:[],months:[],trends:[]};
 const cat=new Map(),shops=new Map(),months=new Map(),products=new Map(),ids=new Set(),names=new Set();
 const add=(map,key,cents)=>map.set(key,(map.get(key)||0)+cents),norm=s=>String(s||'').trim().toLocaleLowerCase('it').replace(/\s+/g,' ');
 for(const r of archive){if(r.deleted||options.from&&r.date<options.from||options.to&&r.date>options.to||options.store&&r.store!==options.store)continue;let counted=false;
  for(const item of r.items||[]){if(options.category&&(item.category||'')!==options.category)continue;const paid=Number(item.price),qty=Number(item.qty);if(!Number.isFinite(paid)||paid<0||!Number.isFinite(qty)||qty<=0)continue;const cents=Math.round(paid*100);totals.totalCents+=cents;totals.itemCount+=qty;counted=true;names.add(norm(item.name));add(cat,item.category||'Senza categoria',cents);add(shops,r.store,cents);add(months,r.date.slice(0,7),cents);
   const size=Number(item.size)||0,unit=size>0?item.unit:'pz',productKey=norm(item.name)+'|'+unit,referenceQty=qty*(size>0?size:1);if(referenceQty<=0)continue;
   if(!products.has(productKey))products.set(productKey,{name:item.name,nickname:item.nickname||'',unit,samples:new Map()});const product=products.get(productKey),sample=product.samples.get(r.id)||{id:r.id,date:r.date,created:r.created||'',paid:0,referenceQty:0};sample.paid+=cents/100;sample.referenceQty+=referenceQty;product.samples.set(r.id,sample);
  }if(counted)ids.add(r.id);
 }
 totals.receiptCount=ids.size;totals.uniqueProducts=names.size;totals.averageCents=ids.size?Math.round(totals.totalCents/ids.size):0;
 const list=map=>[...map].map(([label,cents])=>({label,cents})).sort((a,b)=>b.cents-a.cents||a.label.localeCompare(b.label));totals.categories=list(cat);totals.stores=list(shops);totals.months=[...months].sort(([a],[b])=>a.localeCompare(b)).map(([label,cents])=>({label,cents}));
 for(const product of products.values()){const samples=[...product.samples.values()].sort((a,b)=>a.date.localeCompare(b.date)||a.created.localeCompare(b.created)||a.id.localeCompare(b.id));if(samples.length<2)continue;const first=samples[0],last=samples[samples.length-1],before=first.paid/first.referenceQty,after=last.paid/last.referenceQty;totals.trends.push({name:product.name,nickname:product.nickname,unit:product.unit,firstDate:first.date,lastDate:last.date,before,after,change:after-before,percent:before>0?(after-before)/before*100:null,observations:samples.length});}
 totals.trends.sort((a,b)=>Math.abs(b.percent??0)-Math.abs(a.percent??0)||a.name.localeCompare(b.name));return totals;
}
