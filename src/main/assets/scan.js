// Input: 1536 by 707, weighted red/green intensity.
function scan(a){
 let found=[]
 for(let xShift=-5;xShift<=5;xShift++)for(let y=10;y<676;y++){
  let score=1
  for(const [x,pts] of mask){
   let n=0
   for(const [dx,dy] of pts){
    const i=(y+dy)*1536+x+xShift+dx
    if(a[i]>110&&a[i]-a[i+3072]>38)n++
   }
   score=Math.min(score,n/pts.length)
   if(score<.56)break
  }
  if(score>=.56)found.push({x:557+xShift,y,score})
 }
 return found.sort((a,b)=>b.score-a.score)
}

// Diagnostic only. No action on an existing or repeated prompt.
function observer(){
 let phase='idle',expires=0
 return function(matches,now,sent=false){
  if(sent){
   phase=matches.length?'blocked':'waiting'
   expires=now+8000
   return phase
  }
  if(phase!=='waiting')return phase
  if(now>expires)return phase='expired'
  if(matches.some(m=>Math.abs(m.y-matches[0].y)>4))return phase='blocked'
  if(matches.length)return phase='review'
  return phase
 }
}
