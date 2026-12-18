const fs=require('fs')
const read=name=>fs.readFileSync('src/main/assets/'+name,'utf8')
function demo(){
 const demoSkin=name=>({SnowPeak:'alex',RiverFox:'steve',Storm:'alex'})[name]||'custom'
 const help=()=>alert('Эта настройка доступна на Android')
 window.Native={
  recentNames:()=> '[]',schedule:(run,ticket,ms)=>setTimeout(()=>wakeQueue(run,ticket),ms),
  settings:()=>JSON.stringify({guild:'Демо'}),
  chatEnabled:()=>false,chatConnected:()=>false,panelAllowed:()=>false,showOverlayIntro:()=>false,restrictedSettings:()=>true,appInfo:help,overlayPermission:help,calibrate(){help();calibrationEnded()},cancelCalibration(){calibrationEnded()},kick:help,
  gameState:()=> 'notVisible',status:()=> 'Демо',history:()=>window.lastReport||'',report:(line,j)=>window.lastReport=j,
  token:help,verify:help,remove:help,automatic:help,panel:help,finishRun(){},
  scanSkins(batch,json){
   JSON.parse(json).forEach((name,index)=>skinResult(batch,index,demoSkin(name)))
  },
  recheck(id,user,run,serial,bots){
   if(bots)window.sample.live[user].skin=demoSkin(window.sample.live[user].username)
   const g=window.sample
   checked(run,serial,JSON.stringify({...g,live:{[user]:g.live[user]}}))
  },reset(){},save(){},keyStatus:()=>0,pickKeys:help,keyboard:help,access:help,
  load(){
   const g={id:7,self:1,name:'Демо',live:{},members:[]}
   const now=Math.floor(Date.now()/1000)
   ;['Player','SnowPeak','RiverFox','Storm','Crystal','NorthWind','Ember','SkyBridge'].forEach((username,i)=>{
    const rank=['PLAYER','VIP','PLAYER','PREMIUM','HOLY','ELITE','ETERNAL','DIVINE'][i]
    const p={rank,ranks:[rank],prime:i===6,id:i+1,username,guild:{id:7},online:{value:i===4},lastSeen:now-[1,32,17,3,0,28,21,30][i]*86400,level:i*4+2,playedSeconds:i*14000}
    g.live[p.id]=p
    g.members.push({user:p,status:({0:'LEADER',5:'ELDER',6:'DEPUTY',7:'OFFICER'})[i]||'MEMBER',joined:now-50*86400,guildCoins:310*i,guildExp:780*i})
   })
   window.sample=g
   done(JSON.stringify(g))
  }
 }
}
let page=read('index.html').replace('<link rel=stylesheet href=style.css>','<style>'+read('style.css')+'</style>')
 .replace('<script src=sky.js></script>','<script>('+demo.toString()+')();'+read('sky.js')+'</script>')
 .replace('<script src=queue.js></script>','<script>'+read('queue.js')+'</script>')
 .replace('<script src=rules.js></script>','<script>'+read('rules.js')+'</script>')
 .replace('Проверка никого не исключает','Демо · Вымышленные игроки')
for(const m of page.matchAll(/<script>([\s\S]*?)<\/script>/g))new Function(m[1])
fs.mkdirSync('docs',{recursive:true})
fs.writeFileSync('docs/VimeCleaner.html',page)
