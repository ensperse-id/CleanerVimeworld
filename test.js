const select=require('./src/main/assets/rules'),assert=require('assert')
const p={rank:'PLAYER',ranks:['PLAYER'],prime:false,username:'Test',id:2,online:{value:false},lastSeen:86400,guild:{id:3}}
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
for(const [role,key] of [['OFFICER','protectOfficer'],['ELDER','protectElder'],['DEPUTY','protectDeputy']]){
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
m.status='MEMBER'
for(const rank of ['PLAYER','VIP','PREMIUM','HOLY','IMMORTAL','DIVINE','THANE','ELITE','ETERNAL','CELESTIAL','ABSOLUTE','IMPERIAL','ULTIMATE']){
 p.rank=rank;p.ranks=[rank]
 r.protectedRanks=[];check(1)
 r.protectedRanks=[rank];check(0)
}
p.rank='VIME';p.ranks=['VIME','ULTIMATE'];check(0)
p.prime=true;r.protectedRanks=['PRIME'];check(0)
r.protectedRanks=['VIP'];check(1)
p.rank='PLAYER';p.ranks=['PLAYER'];r.protectedRanks=['PLAYER'];check(1)
p.prime=false;check(0)
r.protectedRanks=[]
m.user={...p,rank:'HOLY',ranks:['HOLY']};check(0)
m.user=p
p.rank='UNKNOWN';p.ranks=['UNKNOWN'];check(0)
p.rank='VIP';p.ranks=['VIP','UNKNOWN'];check(0)
delete p.ranks;check(0)
p.ranks=['VIP'];delete p.prime;check(0)
r.protectOfficer=false;m.status='LEADER';p.prime=false;check(0)
console.log('donation exclusions OK')
p.prime=false;p.rank='PLAYER';p.ranks=['PLAYER'];m.status='MEMBER'
r.bots=true;r.filters=[];r.min=1
for(const skin of ['alex','steve']){
 p.skin=skin;check(1)
 assert.equal(select(g,r,15*86400)[0].skin,skin)
 r.keep=['test'];check(0);r.keep=[]
 p.online.value=true;check(0);p.online.value=false
 m.status='LEADER';check(0);m.status='MEMBER'
 r.protectedRanks=['PLAYER'];check(0);r.protectedRanks=[]
}
p.skin='custom';check(0)
r.filters=[[0,14]];check(1)
r.min=2;check(0);p.skin='alex';check(1)
p.skin='unknown';check(0);r.min=1;check(0)
delete p.skin;check(0)
assert.equal(select(g,r,15*86400,true).length,1)
r.filters=[[0,30]];r.min=2
assert.equal(select(g,r,15*86400,true).length,0)
r.bots=false;r.min=1;p.skin='steve';check(0)
console.log('skin criteria OK')
