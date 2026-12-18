const assert=require('node:assert/strict')
const Queue=require('./src/main/assets/queue')
const rows=[1,2,3].map(id=>({id,role:'MEMBER',donation:'PLAYER',name:'User'+id,hits:['Вклад < 50']}))
const wait=ms=>new Promise(r=>setTimeout(r,ms))
async function test(){
 let calls=[],kicks=[],finished=0
 const create=()=>new Queue(rows.slice(0,2),{guild:22,timeout:80},{
  check:(r,n)=>calls.push(n),kick:(r,n)=>kicks.push(n),show(){},finish(){finished++}
 })
 const q=create()
 q.start();q.start();q.pause();q.result(calls[0],rows[0]);assert.equal(q.index,0)
 q.start();q.result(calls[0],rows[0]);assert.equal(q.index,0)
 q.result(calls[1],rows[0]);q.result(calls[1],rows[0])
 assert.equal(kicks.length,1);assert.equal(q.index,0)
 q.completed(kicks[0]+1);assert.equal(q.index,0)
 q.completed(kicks[0]);q.completed(kicks[0]);assert.equal(q.sentCount,1)
 assert.equal(q.phase,'Интервал');assert.equal(calls.length,2)
 await wait(3020)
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
 const skinChange=create();skinChange.start();skinChange.result(skinChange.serial,{...rows[0],skin:'alex'});assert.equal(skinChange.errors,1);skinChange.stop()
 const pending=create();pending.start();pending.result(pending.serial,rows[0]);pending.stop()
 pending.completed(kicks.at(-1));assert.equal(pending.sentCount,0)
 assert.equal(pending.index,0);assert.equal(kicks.length,2)
 const next=create();next.start();next.result(next.serial,rows[0])
 const first=kicks.at(-1)
 next.completed(first);next.completed(first)
 assert.equal(next.index,1);assert.equal(next.errors,0);assert.equal(next.sentCount,1)
 assert.match(next.log[0],/команды отправлены/)
 assert.equal(next.phase,'Интервал')
 next.pause();next.start();assert.equal(next.phase,'Интервал')
 await wait(3020)
 assert.equal(next.phase,'Проверка')
 next.result(next.serial,rows[1]);next.completed(kicks.at(-1))
 assert.equal(next.index,2);assert.equal(next.sentCount,2)
 assert.equal(next.phase,'Завершено')
 const realTimers={performance:global.performance,setTimeout:global.setTimeout,clearTimeout:global.clearTimeout}
 let now=0,timer
 global.performance={now:()=>now}
 global.setTimeout=(fn,ms)=>timer={fn,ms}
 global.clearTimeout=id=>{if(id===timer)timer=null}
 try{
  const cancelled=create();cancelled.start();cancelled.result(cancelled.serial,rows[0])
  cancelled.completed(kicks.at(-1));cancelled.stop();assert.equal(timer,null)
  const many=Array.from({length:600},(_,id)=>({...rows[0],id:id+1,name:'User'+(id+1)}))
  const full=new Queue(many,{max:10,delay:3000,timeout:1000},{
   check(r,n){calls.push(n)},kick(r,n){kicks.push(n)},show(){},finish(){}
  })
  full.start()
  for(const row of many){
   assert.equal(full.phase,'Проверка')
   full.result(calls.at(-1),row)
   assert.equal(full.phase,'Выполнение')
   full.completed(kicks.at(-1))
   if(full.index<many.length){
    assert.equal(timer.ms,3000)
    now+=2999;timer.fn()
    assert.equal(full.phase,'Интервал');assert.equal(timer.ms,1)
    now++;timer.fn()
   }
  }
  assert.equal(full.phase,'Завершено');assert.equal(full.sentCount,600)
  assert.equal(timer,null)
 }finally{Object.assign(global,realTimers)}
 const quota=create();quota.start()
 const old=quota.serial;quota.limited(old,5);quota.result(old,rows[0])
 assert.equal(quota.phase,'Лимит API');assert.equal(quota.index,0)
 await wait(15);assert.equal(quota.phase,'Проверка');assert.equal(quota.index,0)
 quota.limited(quota.serial,5);quota.stop()
 const checks=calls.length;await wait(15);assert.equal(calls.length,checks)
 const native=create(), wakes=[]
 native.io.schedule=(ticket,ms)=>wakes.push({ticket,ms})
 native.start();native.limited(native.serial,5000)
 assert.equal(wakes[0].ms,5000)
 native.pause();native.wake(wakes[0].ticket);assert.equal(native.phase,'Пауза')
 native.start();native.limited(native.serial,5000)
 native.wake(wakes[1].ticket);assert.equal(native.phase,'Проверка')
 const count=calls.length
 native.wake(wakes[1].ticket);assert.equal(calls.length,count)
 native.limited(native.serial,5000);native.wake(wakes[2].ticket)
 native.limited(native.serial,5000);assert.equal(native.phase,'Лимит API не снят')
 console.log('queue, cancellation and command counts OK')
}
test().catch(e=>{console.error(e);process.exitCode=1})
