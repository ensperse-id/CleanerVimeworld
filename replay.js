const fs=require('fs'),assert=require('assert')
const path='./src/main/assets/'
const {scan,observer}=new Function(fs.readFileSync(path+'mask.js','utf8')+';'+fs.readFileSync(path+'scan.js','utf8')+';return {scan,observer}')()
function frame(n){
 const rgb=fs.readFileSync(process.argv[2]+'/'+String(n).padStart(2,'0')+'.ppm').subarray(-1536*707*3)
 let a=new Uint8Array(1536*707)
 for(let i=0;i<a.length;i++)a[i]=(rgb[3*i]*2+rgb[3*i+1])/3
 return scan(a)
}
const old=observer(),fresh=observer()
for(let n=1;n<=25;n++){
 const m=frame(n)
 const t=n*1000
 const state=old(m,t,n===1)
 assert.equal(state,'blocked')
 const next=fresh(m,t,n===20)
 assert.equal(next,n<20?'idle':n===20?'waiting':'review')
 console.log(n,m[0]?.y,state,next)
}
