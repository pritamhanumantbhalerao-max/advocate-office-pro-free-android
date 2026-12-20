const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const code=fs.readFileSync('app/src/main/java/in/advocateoffice/pro/free/OfficeActivity.java','utf8');
const body=code.match(/private static final String AD_ELIGIBILITY =([\s\S]*?);\s*private final Runnable/)[1];
const js=[...body.matchAll(/"([^"]*)"/g)].map(m=>m[1]).join('');
function run({path='/office.html',locked=false,focus=false,modal=false,menu=false,page='dashboard'}={}){
 const document={
  body:{classList:{contains:k=>k==='locked'&&locked}},
  activeElement:{matches:()=>focus},
  querySelector:sel=>sel.includes('#cashEditOverlay')?modal:sel.split(',').some(x=>x===('#'+page+'.page:not(.hidden)')),
  getElementById:id=>id==='mobileMenu'?{hidden:!menu}:null
 };
 return vm.runInNewContext(js,{document,location:{pathname:path}});
}
for(const page of ['dashboard','invoices','caseList','wallet','officeTools','clients'])assert.equal(run({page}),true,page);
for(const page of ['newInvoice','invoicePreview','settings'])assert.equal(run({page}),false,page);
for(const flags of [{path:'/login.html'},{locked:true},{focus:true},{modal:true},{menu:true}])assert.equal(run(flags),false,JSON.stringify(flags));
console.log('PASS: six browse placements; login, locked, data entry, preview, modal and menu excluded.');
