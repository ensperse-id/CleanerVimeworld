// One outstanding check per run. Invalidate callbacks on pause, stop and timeout.
class ReviewQueue {
 constructor(rows,settings,io){
  this.rows=rows.slice(0,settings.max)
  this.settings=settings
  this.io=io
  this.index=this.errors=this.serial=0
  this.phase='Готово'
  this.log=[]
 }
 invalidate(){
  this.serial++
  clearTimeout(this.timer)
 }
 show(){
  this.io.show(this.phase,this.rows[this.index]?.name||'',this.index,this.rows.length,this.errors,this.log)
 }
 start(){
  if(!['Готово','Пауза'].includes(this.phase))return
  this.phase='Проверка'
  this.next()
 }
 next(){
  this.invalidate()
  const row=this.rows[this.index],serial=this.serial
  if(!row)return this.stop('Завершено')
  this.show()
  this.timer=setTimeout(()=>this.result(serial,null,'Таймаут API'),this.settings.timeout)
  this.io.check(row,serial)
 }
 result(serial,fresh,error){
  if(this.phase!=='Проверка'||serial!==this.serial)return
  this.invalidate()
  const row=this.rows[this.index]
  const valid=fresh&&fresh.id===row.id&&fresh.name===row.name&&fresh.role===row.role&&
    fresh.donation===row.donation&&fresh.hits.length
  if(!valid)this.errors++
  // Exercise both server paths locally. Never connect these simulated signals
  // to Android input, a clipboard or the game window.
  const rehearsal=valid?this.rehearse(fresh):''
  this.log.push(row.name+' · '+(valid?'Тест · '+rehearsal+' · '+fresh.hits.join(', '):
    (error||'Пропуск, изменились условия или нет данных')+' · '+row.hits.join(', ')))
  this.index++
  if(error)return this.stop(error)
  if(this.index===this.rows.length)return this.stop('Завершено')
  this.show()
  this.timer=setTimeout(()=>this.next(),this.settings.delay)
 }
 rehearse(row){
  const session={account:1,server:'MiniGames',guild:this.settings.guild,foreground:true,connected:true}
  const action=new KickTransaction(row,session,this.settings.timeout)
  const event={source:'system',target:row.id,action:'kick',sequence:1}
  if(!action.begin(session,0,0))return 'Команда заблокирована'
  const confirm=this.index%2===0
  if(confirm)action.receive(session,{...event,result:'prompt',text:KickTransaction.prompt},1)
  action.receive(session,{...event,sequence:2,result:'success'},2)
  return confirm?'сценарий с подтверждением':'сценарий без подтверждения'
 }
 pause(){
  if(this.phase!=='Проверка')return
  this.invalidate()
  this.phase='Пауза'
  this.show()
 }
 stop(reason='Остановлено'){
  this.invalidate()
  this.phase=reason
  this.show()
  this.io.finish()
 }
}
if(typeof module!=='undefined')module.exports=ReviewQueue
// Inputs must come from a trusted game adapter. Pixel matches alone have no source
// or transaction ID. The Android dry run supplies synthetic events only.
class KickTransaction {
 constructor(row,session,timeout){
  this.row=row
  this.session={...session}
  this.timeout=timeout
  this.state='ready'
 }
 same(s){
  const a=this.session
  return s&&a.account&&s.account===a.account&&s.server==='MiniGames'&&a.server===s.server&&
    a.guild>0&&a.guild===s.guild&&s.connected===true&&s.foreground===true
 }
 stop(){
  if(this.state!=='success')this.state='blocked'
  return null
 }
 begin(s,sequence,now){
  if(this.state!=='ready'||!this.same(s)||!Number.isSafeInteger(sequence)||
     !/^[a-zA-Zа-яА-ЯёЁ0-9_]{1,32}$/.test(this.row.name))return this.stop()
  this.state='sent'
  this.sequence=sequence
  this.deadline=now+this.timeout
  return '/g kick '+this.row.name
 }
 receive(s,event,now){
  if(!['sent','confirmed'].includes(this.state)||!this.same(s)||now>=this.deadline)return this.stop()
  if(!Number.isSafeInteger(event.sequence))return this.stop()
  if(event.sequence<=this.sequence||event.source==='player')return null
  if(event.source!=='system'||event.target!==this.row.id||event.action!=='kick')return this.stop()
  this.sequence=event.sequence
  if(event.result==='success'){this.state='success';return null}
  if(this.state!=='sent'||event.result!=='prompt'||
   event.text!==KickTransaction.prompt)return this.stop()
  this.state='confirmed'
  this.deadline=now+this.timeout
  return '/guild confirm'
 }
}
KickTransaction.prompt='Для подтверждения действия напишите /guild confirm\nОсторожно! Это действие нельзя отменить!'
if(typeof module!=='undefined')module.exports.KickTransaction=KickTransaction
