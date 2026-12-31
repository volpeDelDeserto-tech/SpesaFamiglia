// The only allowed data representation for future Supabase synchronization.
// Local receipt images and thumbnails never belong in this payload.
function receiptDatabasePayload(receipt){
 const text=(v,max)=>String(v??'').slice(0,max),n=v=>Number(v)||0;
 return {id:text(receipt.id,200),store:text(receipt.store,200),date:text(receipt.date,10),created:text(receipt.created,40),updated:text(receipt.updated,40),deleted:receipt.deleted===true,items:(receipt.items||[]).map(i=>({name:text(i.name,200),original:text(i.original,1000),nickname:text(i.nickname,120),category:text(i.category,40),classified:i.classified===true,metaUpdated:text(i.metaUpdated,40),qty:n(i.qty),price:n(i.price),unitPrice:n(i.unitPrice),size:n(i.size),unit:text(i.unit,4),vat:i.vat==null?null:n(i.vat),pricingUnit:text(i.pricingUnit,4),mixedPrices:i.mixedPrices===true}))};
}
function retainLocalReceiptPhoto(databaseReceipt,localReceipt){return {...receiptDatabasePayload(databaseReceipt),photo:databaseReceipt.deleted?null:(localReceipt?.photo||null)};}
