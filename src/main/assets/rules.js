const donations={
 PLAYER:'Без доната',VIP:'VIP',PREMIUM:'Premium',HOLY:'Holy',IMMORTAL:'Immortal',
 DIVINE:'Divine',THANE:'Thane',ELITE:'Elite',ETERNAL:'Eternal',CELESTIAL:'Celestial',
 ABSOLUTE:'Absolute',IMPERIAL:'Imperial',ULTIMATE:'Ultimate',PRIME:'Prime'
}
const serviceRanks=new Set(['VIME','YOUTUBE','ORGANIZER','DEV','BUILDER','SRBUILDER',
 'MAPLEAD','HELPER','MODER','WARDEN','CHIEF','ADMIN'])
function donationKey(user){
 if(!Array.isArray(user.ranks)||!user.ranks.includes(user.rank)||typeof user.prime!=='boolean')return null
 const paid=new Set()
 for(const rank of user.ranks){
  if(typeof rank!=='string')return null
  if(serviceRanks.has(rank)||rank==='PLAYER')continue
  if(rank==='PRIME'||!Object.prototype.hasOwnProperty.call(donations,rank))return null
  paid.add(rank)
 }
 if(user.prime)paid.add('PRIME')
 if(!paid.size)return user.ranks.length===1&&user.rank==='PLAYER'?'PLAYER':null
 return [...paid].sort().join('+')
}
function standardSkin(skin){return skin==='alex'||skin==='steve'}
function select(g,r,now,planSkins=false){
 const rows=[]
 if((!r.filters.length&&!r.bots)||g.self!=null&&!g.members.some(m=>m.user.id===g.self))return rows
 for(const m of g.members){
  const u=m.user,p=g.live[u?.id]
  if(!Number.isSafeInteger(u?.id)||u.id<=0||typeof u.username!=="string")continue
  const allowed=m.status==='MEMBER'||
   (m.status==='OFFICER'&&r.protectOfficer===false)||
   (m.status==='ELDER'&&r.protectElder===false)||
   (m.status==='DEPUTY'&&r.protectDeputy===false)
  if(!allowed||u.id===g.self||p?.online?.value!==false||
     p.id!==u.id||p.username!==u.username||p.guild?.id!==g.id||
     !/^[a-zA-Zа-яА-ЯёЁ0-9_]{1,32}$/.test(u.username)||
     r.keep.includes(u.username.toLowerCase()))continue
  const donation=donationKey(p)
  if(!donation||donation!==donationKey(u)||donation.split('+').some(key=>r.protectedRanks?.includes(key)))continue
  const days=t=>Number.isSafeInteger(t)&&t>0&&t<=now?Math.floor((now-t)/86400):NaN
  const values=[days(p.lastSeen),m.guildExp,m.guildCoins,p.level,days(m.joined),Number.isFinite(p.playedSeconds)?Math.floor(p.playedSeconds/3600):NaN]
  const hits=[]
  if(!Number.isFinite(values[0])||!Number.isFinite(values[4]))continue
  if(r.filters.some(([i])=>!Number.isFinite(values[i])||values[i]<0))continue
  for(const [i,n,label] of r.filters){
   if(i===0||i===4?values[i]>=n:values[i]<n)hits.push(label+' '+n+' (факт '+values[i]+')')
  }
  if(r.bots){
   if(planSkins){
    if(hits.length+1<r.min)continue
   }else if(standardSkin(p.skin)){
    hits.push('Стандартный скин · '+(p.skin==='alex'?'Алекс':'Стив'))
   }else if(p.skin!=='custom')continue
  }
  if(hits.length>=r.min||r.bots&&planSkins)
   rows.push({id:u.id,name:u.username,role:m.status,donation,hits,skin:r.bots?p.skin:undefined})
 }
 return rows
}
if(typeof module!=='undefined')module.exports=select
