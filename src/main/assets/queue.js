class ReviewQueue {
 constructor(rows,settings,io){
  this.rows=rows.slice(0,settings.max)
  this.settings=settings
  this.io=io
  this.index=this.errors=this.serial=this.success=this.unverified=0
  this.phase='Готово'
  this.log=[]
  this.finished=false
 }
 invalidate(){this.serial++;clearTimeout(this.timer)}
 show(){
  this.io.show(this.phase,this.rows[this.index]?.name||'',this.index,this.rows.length,this.errors,this.log,this.success,this.unverified)
 }
 start(){
  if(this.finished||!['Готово','Пауза'].includes(this.phase))return
  this.next()
 }
 next(){
  if(this.finished)return
  this.phase='Проверка'
  this.invalidate()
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
  this.timer=setTimeout(()=>this.stop('Нет ответа. Проверь чат'),this.settings.timeout*3+10000)
  this.io.kick(fresh,ticket)
 }
 completed(ticket,verified){
  if(this.finished||this.phase!=='Выполнение'||ticket!==this.serial)return
  if(verified===true)this.success++
  else this.unverified++
  const result=verified===true?'исключён':'команды отправлены, результат не подтверждён'
  this.log.push(this.current.name+' · '+result+' · '+this.current.hits.join(', '))
  this.advance()
 }
 advance(){
  this.invalidate()
  this.index++
  if(this.index===this.rows.length)return this.stop('Завершено')
  this.phase='Интервал'
  this.show()
  this.timer=setTimeout(()=>this.next(),this.settings.delay)
 }
 pause(){
  if(!['Проверка','Интервал'].includes(this.phase)||this.finished)return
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
