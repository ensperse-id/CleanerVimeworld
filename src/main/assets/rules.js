function select(g,r,now){
 const rows=[]
 if(!r.filters.length||g.self!=null&&!g.members.some(m=>m.user.id===g.self))return rows
 for(const m of g.members){
  const u=m.user,p=g.live[u?.id]
  if(!Number.isSafeInteger(u?.id)||u.id<=0||typeof u.username!=="string")continue
  const allowed=m.status==='MEMBER'||
   (m.status==='ELDER'&&r.protectElder===false)||
   (m.status==='DEPUTY'&&r.protectDeputy===false)
  if(!allowed||u.id===g.self||p?.online?.value!==false||
     p.id!==u.id||p.username!==u.username||p.guild?.id!==g.id||
     !/^[a-zA-Zа-яА-ЯёЁ0-9_]{1,32}$/.test(u.username)||
     r.keep.includes(u.username.toLowerCase()))continue
  const days=t=>Number.isSafeInteger(t)&&t>0&&t<=now?Math.floor((now-t)/86400):NaN
  const values=[days(p.lastSeen),m.guildExp,m.guildCoins,p.level,days(m.joined),Number.isFinite(p.playedSeconds)?Math.floor(p.playedSeconds/3600):NaN]
  const hits=[]
  if(!Number.isFinite(values[0])||!Number.isFinite(values[4]))continue
  if(r.filters.some(([i])=>!Number.isFinite(values[i])||values[i]<0))continue
  for(const [i,n,label] of r.filters){
   if(i===0||i===4?values[i]>=n:values[i]<n)hits.push(label+' '+n+' (факт '+values[i]+')')
  }
  if(hits.length>=r.min)rows.push({id:u.id,name:u.username,role:m.status,hits})
 }
 return rows
}
if(typeof module!=='undefined')module.exports=select
