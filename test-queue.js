const assert=require('node:assert/strict')
const Queue=require('./src/main/assets/queue')
const {KickTransaction:Kick}=Queue
const rows=[1,2,3].map(id=>({id,role:'MEMBER',donation:'PLAYER',name:'User'+id,hits:['Вклад < 50']}))
const s={account:7,guild:22,server:'MiniGames',connected:true,foreground:true}
const prompt={sequence:5,target:1,source:'system',action:'kick',result:'prompt',text:Kick.prompt}
function sent(){
 const k=new Kick(rows[0],s,100)
 assert.equal(k.begin(s,4,0),'/g kick User1')
 return k
}
const k=sent()
assert.equal(k.receive(s,{...prompt,sequence:4},10),null)
assert.equal(k.receive(s,{...prompt,source:'player'},11),null)
assert.equal(k.receive(s,prompt,12),'/guild confirm')
assert.equal(k.receive(s,prompt,13),null)
assert.equal(k.receive(s,{...prompt,sequence:6,result:'success'},14),null)
assert.equal(k.state,'success')
assert.equal(k.begin(s,6,15),null)
const direct=sent()
direct.receive(s,{...prompt,result:'success'},1)
assert.equal(direct.state,'success')
for(const change of [{account:8},{guild:23},{server:'Lobby'},{connected:false},{foreground:false}]){
 const run=sent()
 assert.equal(run.receive({...s,...change},prompt,10),null)
 assert.equal(run.state,'blocked')
}
for(const change of [{source:'unknown'},{target:2},{action:'transfer'},{text:'Player: '+Kick.prompt},{result:'unknown'}]){
 const run=sent()
 assert.equal(run.receive(s,{...prompt,...change},10),null)
 assert.equal(run.receive(s,prompt,20),null)
 assert.equal(run.state,'blocked')
}
assert.equal(sent().receive(s,prompt,101),null)
const stopped=sent();stopped.stop()
assert.equal(stopped.receive(s,prompt,11),null)
const duplicate=sent()
duplicate.receive(s,prompt,1)
assert.equal(duplicate.receive(s,{...prompt,sequence:6},2),null)
assert.equal(duplicate.state,'blocked')
const wait=ms=>new Promise(r=>setTimeout(r,ms))
async function test(){
 let calls=[],finished=0
 const create=()=>new Queue(rows,{guild:22,max:2,delay:5,timeout:80},{
  check:(r,n)=>calls.push(n),show(){},finish(){finished++}
 })
 const q=create()
 q.start();q.start();q.pause();q.result(calls[0],rows[0]);assert.equal(q.index,0)
 q.start();q.result(calls[0],rows[0]);assert.equal(q.index,0)
 q.result(calls[1],rows[0]);q.result(calls[1],rows[0])
 await wait(15)
 assert.equal(calls.length,3)
 q.result(calls[2],{...rows[1],role:'ELDER'})
 assert.equal(q.index,2);assert.equal(q.errors,1);assert.equal(finished,1)
 const b=create();b.start();b.stop();b.result(calls.at(-1),rows[0]);assert.equal(b.index,0)
 const c=create();c.start();c.result(c.serial,null,'Ошибка API')
 assert.equal(c.errors,1);assert.equal(c.phase,'Ошибка API')
 const d=create();d.start();await wait(100)
 assert.equal(d.phase,'Таймаут API');assert.equal(finished,4)
 const changed=create();changed.start()
 changed.result(changed.serial,{...rows[0],donation:'VIP'})
 assert.equal(changed.errors,1);changed.stop()
 console.log('queue and synthetic chat protocol OK')
}
test().catch(e=>{console.error(e);process.exitCode=1})
