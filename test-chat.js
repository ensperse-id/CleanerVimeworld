const fs=require('fs')
function read(f){
 let rgb=fs.readFileSync(f).subarray(-1536*707*3),gray=new Uint8Array(1536*707)
 for(let i=0;i<gray.length;i++)gray[i]=(rgb[3*i]*2+rgb[3*i+1])/3
 return gray
}
const path='./src/main/assets/'
const frame=read(process.argv[2])
let blocks=[[490,135,0],[200,265,0],[100,418,18]]
let mask=blocks.map(([x,w,dy])=>{
 let points=[]
 for(let dx=0;dx<w;dx+=2)for(let y=-7;y<=7;y++){
  let i=(587+dy+y)*1536+x+dx
  if(frame[i]>137&&frame[i]-frame[i+1536*2]>65)points.push([dx,dy+y])
 }
 return [x,points]
})
fs.writeFileSync(path+'mask.js','const mask='+JSON.stringify(mask))
const detect=new Function('mask',fs.readFileSync(path+'scan.js','utf8')+';return scan')(mask)
for(let f of process.argv.slice(2)){
 let a=read(f)
 console.log(f,detect(a))
}
