let cloudBusy=false;
function renderCloudStatus(state){
 const active=state.connected===true;$('#cloudConnection').textContent=active?'Account famiglia collegato':'Solo archivio locale';$('#cloudConnection').className=active?'notice':'muted';
 for(const field of ['url','key','email'])$('#cloud'+field.charAt(0).toUpperCase()+field.slice(1)).value=state[field]||'';
 $('#cloudLastSync').textContent=state.lastSync?'Ultima sincronizzazione: '+new Date(state.lastSync).toLocaleString('it-IT'):'Nessuna sincronizzazione completata.';
 $('#cloudSync').hidden=!active;$('#cloudLogout').hidden=!active;$('#cloudLogin').textContent=active?'Aggiorna accesso e sincronizza':'Accedi e sincronizza';
}
function cloudStart(message){if(saving||recognizing||cloudBusy){toast('Attendi il completamento dell’operazione in corso');return false;}cloudBusy=true;storageBusy(true);document.querySelectorAll('#cloudPanel input,#cloudPanel button').forEach(e=>e.disabled=true);$('#cloudMessage').textContent=message;$('#cloudMessage').className='muted processing';return true;}
function cloudFinish(type,value){let data;try{data=JSON.parse(value);}catch(e){data={};}cloudBusy=false;storageBusy(false);document.querySelectorAll('#cloudPanel input,#cloudPanel button').forEach(e=>e.disabled=false);$('#cloudPassword').value='';renderCloudStatus(data.status||{});if(data.archive){receipts=data.archive.receipts;render();storageStatus();}$('#cloudMessage').textContent=data.message||(type==='cloudError'?'Operazione non riuscita. I dati restano sul telefono.':'Disconnesso. I dati locali sono conservati.');$('#cloudMessage').className=type==='cloudError'?'error':'notice';}
function initCloud(){
 if(typeof Android.cloudStatus!=='function'){$('#cloudMessage').textContent='Per attivare la sincronizzazione installa la versione aggiornata dell’APK.';$('#cloudLogin').disabled=true;return;}
 try{renderCloudStatus(JSON.parse(Android.cloudStatus()));}catch(e){renderCloudStatus({});}
 $('#cloudLogin').onclick=()=>{const config={url:$('#cloudUrl').value.trim(),key:$('#cloudKey').value.trim(),email:$('#cloudEmail').value.trim(),password:$('#cloudPassword').value};if(!config.url||!config.key||!config.email||!config.password){$('#cloudMessage').textContent='Compila Project URL, chiave pubblica, email e password della famiglia.';$('#cloudMessage').className='error';return;}if(!confirm('Sincronizzare tutti gli acquisti di questo telefono con l’account '+config.email+'? Le foto resteranno sul telefono. Usa lo stesso account sugli altri telefoni della famiglia.'))return;if(cloudStart('Accesso e sincronizzazione dei dati in corso…'))Android.cloudLogin(JSON.stringify(config));};
 $('#cloudSync').onclick=()=>{if(cloudStart('Sincronizzazione in corso… Le foto restano sul telefono.'))Android.cloudSync();};
 $('#cloudLogout').onclick=()=>{if(!confirm('Disconnettere questo telefono? Gli acquisti e le foto locali resteranno disponibili.'))return;if(cloudStart('Disconnessione in corso…'))Android.cloudLogout();};
}
