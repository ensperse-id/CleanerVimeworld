const select=require('./src/main/assets/rules'),assert=require('assert')
const p={username:'Test',id:2,online:{value:false},lastSeen:86400,guild:{id:3}}
const m={status:'MEMBER',user:p,guildCoins:10,joined:86400}
const g={id:3,self:1,members:[{user:{id:1}},m],live:{2:p}}
const r={filters:[[0,14],[2,10]],min:2,keep:[]}
function check(n){assert.equal(select(g,r,15*86400).length,n)}
check(0);r.min=1;check(1);r.min=2;m.guildCoins=9;check(1)
p.online.value=true;check(0);p.online.value=false;m.status='OFFICER';check(0)
m.status='MEMBER';r.keep=['test'];check(0);r.keep=[];p.lastSeen=0;check(0)
p.lastSeen=86400;r.filters=[];check(0)
delete g.self
r.filters=[[0,14],[2,10]];check(1)
m.status='LEADER';check(0);m.status='MEMBER'
p.guild.id=4;check(0);p.guild.id=3
delete p.online;check(0);p.online={value:false}
delete m.guildCoins;check(0)
console.log('filters OK')
m.guildCoins=9
for(const [role,key] of [['ELDER','protectElder'],['DEPUTY','protectDeputy']]){
 m.status=role
 check(0)
 r[key]=false;check(1)
 assert.equal(select(g,r,15*86400)[0].role,role)
 p.online.value=true;check(0);p.online.value=false
 r.keep=['test'];check(0);r.keep=[]
 r[key]=true;check(0)
}
r.protectDeputy=r.protectElder=false
for(const role of ['LEADER','OFFICER','UNKNOWN',undefined,null]){
 m.status=role;check(0)
}
console.log('guild roles OK')
