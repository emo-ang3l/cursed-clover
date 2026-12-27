const fs=require('fs');
const asset=(file,o)=>fs.writeFileSync('src/main/resources/assets/clover/'+file,JSON.stringify(o));
for(const [form,file] of [['jester','leprechaun_jester'],['seer','moira']]){
 const m=JSON.parse(fs.readFileSync(file+'.bbmodel'));
  function bone(n){
  const g=m.groups.find(g=>g.uuid===n.uuid);
  const children=n.children.filter(u=>typeof u==='object').map(bone);
  const cubes=n.children.filter(u=>typeof u==='string').map(u=>{
   const e=m.elements.find(e=>e.uuid===u);
   return {from:e.from,to:e.to,pivot:e.origin,rot:e.rotation||[0,0,0],uv:['north','south','west','east','up','down'].map(f=>e.faces[f].uv)};
  });
  const clips={};
  for(let a of m.animations){
   let tracks={};
   for(let k of a.animators[g.uuid]?.keyframes||[]){
    let {x,y,z}=k.data_points[0];
    (tracks[k.channel]??=[]).push([k.time,+x,+y,+z]);
   }
   for(let arr of Object.values(tracks))arr.sort((a,b)=>a[0]-b[0]);
   clips[a.name]=tracks;
  }
  return {pivot:g.origin,cubes,children,clips};
 }
 asset('rig/'+form+'.json',{root:bone(m.outliner[0]),lengths:Object.fromEntries(m.animations.map(a=>[a.name,a.length]))});
}