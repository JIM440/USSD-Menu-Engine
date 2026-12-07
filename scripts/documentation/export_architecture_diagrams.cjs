// Run with the bundled Node runtime; pass its package directory as argument 1.
const fs=require('fs');
const path=require('path');
const sharp=require(require.resolve('sharp',{paths:[process.argv[2]]}));
const root=path.resolve(__dirname,'../..');
const source=path.join(root,'docs/diagrams/source');
const output=path.join(root,'docs/diagrams/exports');
fs.mkdirSync(output,{recursive:true});
(async()=>{
 for(const name of ['implemented-architecture','purchase-sequence','session-lifecycle','operator-integration','technology-map','menu-map']){
  await sharp(path.join(source,name+'.svg'),{density:192}).png().toFile(path.join(output,name+'.png'));
  process.stdout.write(name+' exported\n');
 }
})().catch(error=>{process.stderr.write(String(error));process.exitCode=1});
