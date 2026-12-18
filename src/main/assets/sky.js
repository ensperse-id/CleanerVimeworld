// Tiny pixel landscape. All artwork is local and deterministic.
function landscape(){
 const ctx=document.querySelector('canvas').getContext('2d')
 let seed=317
 function rand(){seed=seed*16807%2147483647;return seed/2147483647}
 function rect(x,y,w,h,c){ctx.fillStyle=c;ctx.fillRect(Math.floor(x),Math.floor(y),w,h)}
 let glow=ctx.createRadialGradient(106,65,0,106,65,114)
 ;['#ffd4c1','#fa89bd','#8861d7','#3452ac','#132d66','#081736'].forEach((c,i)=>glow.addColorStop(i/5,c))
 rect(0,0,216,92,glow)
 for(let i=0;i<122;i++){
  let x=rand()*216,y=rand()*48
  rect(x,y,1,1,'#d7fbffbb')
  if(i%13===0){rect(x-1,y,3,1,'#b2ebff99');rect(x,y-1,1,3,'#b2ebff99')}
 }
 for(let i=0;i<33;i++)rect(rand()*216,44+rand()*22,3+Math.floor(rand()*25),1,'#ffb9dc55')
 for(let layer=0;layer<3;layer++){
  for(let x=0;x<216;x+=2){
   let h=Math.floor((Math.abs(x-108)*.28+7*Math.sin(x*.12+layer*4)+rand()*3)/2)*2
   let y=66+layer*7-h
   rect(x,y,2,92-y,['#5f4d9c','#292c67','#101d42'][layer])
   if(layer===0)rect(x,y,2,1,'#ffa7dd99')
   if(layer===2&&rand()<.27){
    let k=4+Math.floor(rand()*10)
    for(let j=0;j<k;j++){let w=Math.floor(j/4);rect(x-w,y-k+j,w*2+1,2,'#101d42')}
   }
  }
 }
 for(let [x,y] of [[26,29],[43,41],[173,35],[190,23]]){
  rect(x,y,8,42,'#111e48');rect(x+6,y,2,34,'#354684')
  for(let j=0;j<3;j++)rect(x-1+j*4,y-3,2,4,'#101941')
  for(let j=0;j<3;j++)rect(x+3,y+4+7*j,1,3,'#ffbf91')
  rect(x+3,y-12,1,12,'#15224a');rect(x+4,y-12,7,4,'#ff549c');rect(x+10,y-11,3,4,'#da447e')
 }
 const cube=['...aaaaaaa...','..abbbbbbbc..','.abdddddddce.','abdddddddceef','aaaaaaaaaaeff','aggggggggheff','agiiiiiiiheff','agijjjjjiheff','agijjjjjiheff','agiiiiiiihef.','agggggggghf..','ahhhhhhhhh...']
 const colors={a:'#cbfaff',b:'#91e9ff',c:'#64ceff',d:'#51c4ff',e:'#348aff',f:'#1941b2',g:'#467aff',h:'#3053db',i:'#43caff',j:'#94ffff'}
 cube.forEach((row,y)=>[...row].forEach((v,x)=>{if(colors[v])rect(95+2*x,8+2*y,2,2,colors[v])}))
 const glyphs={V:'111111111111111011101000100',I:'1111100100001000010011111',M:'1000111011101011000110001',E:'1111110000111101000011111',C:'1111110000100001000011111',L:'1000010000100001000011111',A:'0111010001111111000110001',N:'1000111001101011001110001',R:'1111010001111101010010011'}
 glyphs.V='1000110001100010101000100'
 glyphs.U='1000110001100011000101110';glyphs.T='1111100100001000010000100';glyphs.S='0111110000011100000111110'
 for(let dy of [3,1,0]){
 let x=28
 for(const ch of 'VIME UTILITIES'){
  if(ch===' '){x+=6;continue}
  ;[...glyphs[ch]].forEach((v,i)=>{if(v==='1')rect(x+2*(i%5),39+2*Math.floor(i/5)+dy,2,2,dy===3?'#202857':dy?'#5696dd':'#ffffff')})
  x+=12
 }
 }
}
landscape()
