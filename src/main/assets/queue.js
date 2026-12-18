class ReviewQueue {
 constructor(rows,settings,io){
  this.rows=rows.slice()
  this.settings=settings
  this.io=io
  this.index=this.errors=this.serial=this.sentCount=0
  this.phase='Готово'
  this.nextAllowedAt=0
  this.quotaRetries=0
  this.log=[]
  this.finished=false
 }
 invalidate(){this.serial++;clearTimeout(this.timer)}
 show(){
  this.io.show(this.phase,this.rows[this.index]?.name||'',this.index,this.rows.length,this.errors,this.log,this.sentCount)
 }
 start(){
  if(this.finished||!['Готово','Пауза'].includes(this.phase))return
  this.next()
 }
 next(){
  if(this.finished)return
  this.invalidate()
  const remaining=Math.ceil(this.nextAllowedAt-performance.now())
  if(remaining>0){
   this.phase='Интервал'
   this.show()
   this.schedule(remaining)
   return
  }
  this.phase='Проверка'
  const row=this.rows[this.index],serial=this.serial
  if(!row)return this.stop('Завершено')
  this.show()
  this.timer=setTimeout(()=>this.result(serial,null,'Таймаут API'),this.settings.timeout)
  this.io.check(row,serial)
 }
 result(serial,fresh,error){
  if(this.phase!=='Проверка'||serial!==this.serial||this.finished)return
  this.invalidate()
  const row=this.rows[this.index]
  if(error)return this.stop(error)
  if(!fresh||fresh.id!==row.id||fresh.name!==row.name||fresh.role!==row.role||
    fresh.donation!==row.donation||fresh.skin!==row.skin||!fresh.hits.length){
   this.errors++
   this.log.push(row.name+' · пропуск, изменились условия или нет данных · '+row.hits.join(', '))
   this.advance()
   return
  }
  this.phase='Выполнение'
  this.current=fresh
  this.show()
  const ticket=this.serial
  this.timer=setTimeout(()=>this.stop('Таймаут отправки. Проверь чат'),this.settings.timeout*3+10000)
  this.io.kick(fresh,ticket)
 }
 completed(ticket){
  if(this.finished||this.phase!=='Выполнение'||ticket!==this.serial)return
  this.nextAllowedAt=performance.now()+3000
  this.sentCount++
  this.log.push(this.current.name+' · команды отправлены · '+this.current.hits.join(', '))
  this.advance()
 }
 advance(){
  this.invalidate()
  this.index++
  this.quotaRetries=0
  if(this.index===this.rows.length)return this.stop('Завершено')
  this.next()
 }
 limited(serial,ms){
  if(this.finished||this.phase!=='Проверка'||serial!==this.serial)return
  if(++this.quotaRetries>3)return this.stop("Лимит API не снят")
  if(!Number.isFinite(ms)||ms<=0||ms>300000)return this.stop('Лимит API')
  this.invalidate()
  this.phase='Лимит API'
  this.show()
  this.schedule(ms)
 }
 schedule(ms){
  const ticket=this.serial
  if(this.io.schedule)this.io.schedule(ticket,ms)
  else this.timer=setTimeout(()=>this.wake(ticket),ms)
 }
 wake(ticket){
  if(this.finished||ticket!==this.serial||!['Интервал','Лимит API'].includes(this.phase))return
  this.next()
 }
 pause(){
  if(!['Проверка','Интервал','Лимит API'].includes(this.phase)||this.finished)return
  this.invalidate()
  this.phase='Пауза'
  this.show()
 }
 stop(reason='Остановлено'){
  if(this.finished)return
  this.finished=true
  this.invalidate()
  if(reason!=='Завершено'&&this.rows[this.index]){
   if(reason!=='Остановлено')this.errors++
   this.log.push(this.rows[this.index].name+' · '+reason)
  }
  this.phase=reason
  this.show()
  this.io.finish()
 }
}
if(typeof module!=='undefined')module.exports=ReviewQueue
