import {mkdirSync,writeFileSync} from 'node:fs';import {dirname} from 'node:path';
const [fingerprint,destination]=process.argv.slice(2);
if(!fingerprint||!destination||!/^([0-9A-Fa-f]{2}:){31}[0-9A-Fa-f]{2}$/.test(fingerprint))throw new Error('Provide actual signing SHA-256 fingerprint and destination.');
mkdirSync(dirname(destination),{recursive:true});
writeFileSync(destination,JSON.stringify([{relation:['delegate_permission/common.handle_all_urls'],target:{namespace:'android_app',package_name:'in.advocateoffice.pro.free',sha256_cert_fingerprints:[fingerprint.toUpperCase()]}}],null,2)+'\n')
