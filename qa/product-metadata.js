const PRODUCT_CATEGORIES=['frutta','pasta','dolci','verdura','pulizia','carne','surgelati','pesce','bevande','latticini'];
const textKey=s=>String(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/[^a-z0-9]+/g,' ').trim();
function suggestProductMetadata(name,history=[]){
 const norm=textKey(name),exact=s=>textKey(s).replace(/ /g,'');
 const learned=history.filter(i=>(i.classified||i.nickname||i.category)&&exact(i.name)===exact(name)).sort((a,b)=>String(b.metaUpdated||'').localeCompare(String(a.metaUpdated||'')))[0];
 if(learned)return {nickname:learned.nickname||'',category:learned.category||'',source:'history'};
 const rules=[
  [/\b(?:fiordifrutta|confettur\w*|marmellat\w*)\b/,'marmellata','dolci'],
  [/\b(?:mascarpone|cheddar|caciotta)\b/,n=>n.includes('mascarpone')?'mascarpone':n.includes('cheddar')?'cheddar':'caciotta','latticini'],
  [/\b(?:pr cotto|prosc\w* cotto)\b/,'prosciutto cotto','carne'],
  [/\b(?:macinato|bovin\w*)\b/,'carne macinata','carne'],
  [/\b(?:p sfoglia|pasta sfoglia|lasagne sfoglia)\b/,n=>n.includes('lasagne')?'lasagne':'pasta sfoglia','pasta'],
  [/\b(?:piadina|piadine)\b/,'piadina',''],
  [/\b(?:bisc|bucaneve|gocciole)\b/,'biscotti','dolci'],
  [/\b(?:liq piatti|detersivo piatti)\b/,'detersivo piatti','pulizia'],
  [/\b(?:scioglim\w*|smacchiator\w*)\b/,'smacchiatore','pulizia'],
  [/\blenticch\w*\b/,'lenticchie','verdura'],
  [/\b(?:chips|patatine)\b/,'patatine',''],
  [/\b(?:orogel|findus|surgel\w*|gelat[oi])\b/,n=>/gelat[oi]/.test(n)?'gelato':/zupp/.test(n)?'zuppa surgelata':/verdur|spinac|broccol|minestron/.test(n)?'verdure surgelate':'prodotto surgelato','surgelati'],
  [/\b(?:ric\s*sap|sapone|sap\b)/,'sapone','pulizia'],
  [/\b(?:det\s*intimo|detergente intimo)/,'detergente intimo','pulizia'],
  [/\b(?:doccia|bagnoschiuma)/,'bagnoschiuma','pulizia'],
  [/\b(?:lavas\w*|lavastoviglie)/,'detersivo lavastoviglie','pulizia'],
  [/\b(?:detersivo|detergente|ammorbidente|candeggina|sgrassatore)/,n=>n.includes('ammorbidente')?'ammorbidente':n.includes('candeggina')?'candeggina':'detersivo','pulizia'],
  [/\b(?:tovagli\w*|carta igienica|scottex)/,n=>n.includes('tovagli')?'tovaglioli':n.includes('igienica')?'carta igienica':'carta da cucina','pulizia'],
  [/\b(?:succo|skipper|bibita|acqua minerale|coca cola|caffe|birra|vino)\b/,n=>/succo|skipper/.test(n)?'succo di frutta':/caffe/.test(n)?'caffè':/acqua/.test(n)?'acqua':/birra/.test(n)?'birra':/vino/.test(n)?'vino':'bibita','bevande'],
  [/\b(?:marmellat\w*|confettur\w*)/,'marmellata','dolci'],
  [/\b(?:yog\b|yogurt)/,'yogurt','latticini'],
  [/\b(?:parmig\w*|grana\b|gouda|edamer|formaggio|camoscio d oro)/,'formaggio','latticini'],
  [/\b(?:mozzarell\w*|ricotta|burro|latte|panna)\b/,n=>n.includes('mozzarell')?'mozzarella':n.includes('ricotta')?'ricotta':n.includes('burro')?'burro':n.includes('panna')?'panna':'latte','latticini'],
  [/\b(?:spaghetti|orecchiette|tagliatelle|fusilli|rigatoni|penne|tortellini|ravioli|pasta)\b|\bbarilla n \d+/,'pasta','pasta'],
  [/\b(?:biscott\w*|merend\w*|cornett\w*|brioche\w*|tort[ae]|cioccolat\w*|caramell\w*)\b/,n=>/biscott/.test(n)?'biscotti':/cioccolat/.test(n)?'cioccolato':/caramell/.test(n)?'caramelle':/tort[ae]/.test(n)?'torta':'merendine','dolci'],
  [/\b(?:pollo|tacchino|manzo|vitello|maiale|salsicc\w*|prosciutto|salame|bresaola)\b/,n=>['pollo','tacchino','manzo','vitello','maiale','prosciutto','salame','bresaola'].find(t=>n.includes(t))||'salsicce','carne'],
  [/\b(?:tonno|salmone|sgombro|sardine|merluzzo|orata|branzino|gamber\w*)\b/,n=>['tonno','salmone','sgombro','sardine','merluzzo','orata','branzino'].find(t=>n.includes(t))||'gamberi','pesce'],
  [/\b(?:banan\w*|mele|pere|kiwi|lampon\w*|fragol\w*|aranc\w*|mandarin\w*|limon\w*|uva|ananas|pesche|susine|mango)\b/,n=>/banan/.test(n)?'banane':/lampon/.test(n)?'lamponi':/fragol/.test(n)?'fragole':/aranc/.test(n)?'arance':/mandarin/.test(n)?'mandarini':/limon/.test(n)?'limoni':['mele','pere','kiwi','uva','ananas','pesche','susine','mango'].find(t=>n.includes(t))||'frutta','frutta'],
  [/\b(?:finocch\w*|cappucc\w*|broccol\w*|spinac\w*|zucchin\w*|pomodor\w*|carot\w*|insalat\w*|patat\w*|cipoll\w*|cannellini|fagiol\w*)\b/,n=>/finocch/.test(n)?'finocchi':/cappucc/.test(n)?'cavolo cappuccio':/broccol/.test(n)?'broccoli':/spinac/.test(n)?'spinaci':/zucchin/.test(n)?'zucchine':/pomodor/.test(n)?'pomodori':/carot/.test(n)?'carote':/insalat/.test(n)?'insalata':/patat/.test(n)?'patate':/cipoll/.test(n)?'cipolle':'fagioli','verdura'],
  [/\bfarina\b/,'farina',''],[/\bsale (?:grosso|fino|iod\w*)\b/,'sale',''],[/\bpane\b/,'pane','']
 ];
 for(const [re,nickname,category] of rules)if(re.test(norm))return {nickname:typeof nickname==='function'?nickname(norm):nickname,category,source:'suggestion'};
 return {nickname:'',category:'',source:''};
}
function productMatches(item,query,category=''){const fields=textKey([item.name,item.nickname,item.category].join(' '));return (!category||item.category===category)&&textKey(query).split(' ').filter(Boolean).every(word=>fields.includes(word));}
