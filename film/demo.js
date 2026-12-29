(()=>{
const day=n=>new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date(Date.now()+86400000*n));
const clients=['Client A','Client B','Client C'].map((name,i)=>({name,id:'c'+i,address:['Pune','Khed','Junnar'][i]}));
const ecourtCases=['Pune','Khed','Junnar','Pune','Khed','Pune'].map((v,i)=>({cino:'MHTE00000000000'+i,establishment_name:v+' Court',reg_no:125+i,reg_year:'2026',type_name:i%2?'RCC':'RCS',petparty_name:clients[i%3].name,resparty_name:'Party '+(i+1),date_next_list:day(i<3?0:1),officeBoardV1:{day:day(i<3?0:1),status:i===2?'Completed':'Waiting',time:['10:30','12:00','14:30'][i%3]}}));
window.cloud={canWrite:true,permission:'owner',revision:1,userId:'demo',access:'active',data:{settings:{name:'Adv. Demo',address:'Pune'},clients,invoices:[],ecourtCases,dailyReceipts:[],officeExpenses:[],officeRegister:[],officeDocuments:[],invoiceSeq:{}}};
window.saveOfficeState=async(d,r)=>({revision:r+1});
const s=document.createElement('script');s.src='/office-core.js';
s.onload=()=>{
 if(!window.aopOfficeReady){console.error('not ready');return}
 document.body.classList.remove('locked');document.getElementById('loadingNotice').hidden=true;
 const tap=q=>document.querySelector(q)?.click();
 const actions=[
  ()=>tap('.cbStats button'),()=>tap('.cbDays button:last-child'),()=>tap('.cbStats button'),
  ()=>{tap('.cbStats button');document.querySelector('#homeLegalGrid').scrollIntoView({behavior:'smooth',block:'center'})},
  ()=>showTab('caseList'),()=>tap('#caseCalendarView'),()=>navigateOffice('legalWorkspace','preparation'),
  ()=>navigateOffice('legalWorkspace','draft'),()=>showTab('documentStudio'),()=>showTab('clients'),
  ()=>showTab('newInvoice'),()=>showTab('wallet'),()=>tap('#walletAddIncome'),()=>{document.querySelector('dialog[open]')?.close();showTab('dashboard')},
  ()=>navigateOffice('legalWorkspace','notice'),()=>navigateOffice('legalWorkspace','planner'),()=>showTab('staffManagement'),
  ()=>navigateOffice('legalWorkspace','calculator'),()=>showTab('dashboard')];
 console.log('DEMO_START');
 actions.forEach((f,i)=>setTimeout(()=>{try{f()}catch(e){console.error(String(e))}console.log('SCENE '+i)},(i+1)*3700))
};document.body.append(s);
})();
