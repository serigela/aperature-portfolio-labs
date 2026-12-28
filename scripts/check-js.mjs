import {readdirSync} from 'node:fs';
import {spawnSync} from 'node:child_process';
import {join} from 'node:path';

const sources=[
 ...readdirSync('src/main/resources/static').filter(file=>file.endsWith('.js')).map(file=>join('src/main/resources/static',file)),
 ...readdirSync('scripts').filter(file=>file.endsWith('.mjs')).map(file=>join('scripts',file))
].sort();
if(!sources.length)throw Error('No JavaScript sources found');
for(const file of sources){
 const run=spawnSync(process.execPath,['--check',file],{stdio:'inherit'});
 if(run.error)throw run.error;
 if(run.status!==0)process.exit(run.status??1);
}
console.log('Syntax checked '+sources.length+' JavaScript modules and tests');
