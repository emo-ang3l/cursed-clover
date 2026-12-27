const fs=require('fs'),path=require('path'),z=require('zlib');
function save(file,data){
 file='src/main/resources/'+file;
 fs.mkdirSync(path.dirname(file),{recursive:true});
 fs.writeFileSync(file,Buffer.isBuffer(data)?data:JSON.stringify(data));
}
const asset=(file,data)=>save('assets/clover/'+file,data);
save('pack.mcmeta',{pack:{pack_format:15,description:'Cursed Clover'}});
for(const form of ['calm','feral','crawler']){
 const file=form==='crawler'?'leprechaun_phase2.bbmodel':'leprechaun_'+form+'_mouth.bbmodel';
 const m=JSON.parse(fs.readFileSync(file));
 asset('textures/entity/'+form+'.png',Buffer.from(m.textures[0].source.split(',')[1],'base64'));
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
asset('sounds.json',Object.fromEntries(['laugh','patter','stomp','scream'].map(s=>[s,{sounds:['clover:'+s]}])));
for(let ru of [true,false])asset('lang/'+(ru?'ru_ru':'en_us')+'.json',{
 'item.clover.clover':ru?'Четырёхлистник':'Four-leaf Clover','block.clover.pot':ru?'Чан с золотом':'Pot of Gold','entity.clover.keeper':ru?'Лепрекон':'Leprechaun'});
save('data/forge/loot_modifiers/global_loot_modifiers.json',{replace:false,entries:['clover:luck']});
save('data/clover/loot_modifiers/luck.json',{type:'clover:luck',conditions:[]});
asset('blockstates/pot.json',{variants:{'':{model:'clover:block/pot'}}});
asset('models/item/pot.json',{parent:'clover:block/pot'});
const elements=[];
function box(from,to,texture){
 elements.push({from,to,faces:Object.fromEntries(['up','down','north','south','east','west'].map(f=>[f,{texture:'#'+texture}]))});
}
box([2,1,2],[14,9,14],'body');box([1,8,1],[15,10,15],'rim');
box([2,10,2],[14,11,14],'gold');box([4,11,4],[12,12,12],'gold');
for(let i of [2,10])for(let j of [2,10])box([i,0,j],[i+4,2,j+4],'body');
for(let i of [0,14])box([i,6,6],[i+2,9,10],'rim');
for(let [x,y,z] of [[5,12,6],[8,12,9],[3,11,3],[9,11,3]])box([x,y,z],[x+3,y+1,z+2],'gold');
asset('models/block/pot.json',{parent:'minecraft:block/block',textures:{particle:'minecraft:block/gold_block',body:'minecraft:block/polished_blackstone',rim:'minecraft:block/cauldron_side',gold:'minecraft:block/gold_block'},elements});
asset('models/item/clover.json',{parent:'minecraft:item/generated',textures:{layer0:'clover:item/clover'}});
function chunk(n,b){
 let t=Buffer.from(n),o=Buffer.alloc(b.length+12);o.writeUInt32BE(b.length);t.copy(o,4);b.copy(o,8);
 let c=-1;for(let a of Buffer.concat([t,b])){c^=a;for(let j=0;j<8;j++)c=c>>>1^((c&1)?0xedb88320:0)}
 o.writeUInt32BE((c^-1)>>>0,b.length+8);return o
}
const raw=Buffer.alloc(65*16),h=Buffer.alloc(13);h.writeUInt32BE(16);h.writeUInt32BE(16,4);h[8]=8;h[9]=6;
for(let y=0;y<16;y++)for(let x=0;x<16;x++){
 let i=Math.min(x,15-x),j=Math.min(y,15-y);
 let v=['........','...###..','..#HHG#.','.#HHGGG#','.#HGGDG#','.#GGDDG#','..#GGDG#','...####G'][j][i];
 if(y>=8&&Math.abs(x-8+(y-8)*.55)<1)v='D';
 if(v!=='.')raw.writeUInt32BE(({'#':0x123322ff,H:0xc2ec55ff,G:0x61b536ff,D:0x286628ff})[v],1+y*65+4*x)
}
asset('textures/item/clover.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',h),chunk('IDAT',z.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]));
const coin = [
 '.....bbbbbb.....',
 '...bbhhhhhhbb...',
 '..bhhyyyyyyggb..',
 '.bhyyggggggygdb.',
 '.bhygddddddggdb.',
 'bhygdyyyyyydggdb',
 'bhygdyhhhyydggdb',
 'bhygdyyyyyydggdb',
 'bhygdggggggdggdb',
 'bhygddddddddggdb',
 'bgygggggggggggdb',
 '.bgyyyyyyyyggdb.',
 '.bdgggggggggddb.',
 '..bddggggggddb..',
 '...bbddddddbb...',
 '.....bbbbbb.....'
];
raw.fill(0);
for(let y=0;y<16;y++)for(let x=0;x<16;x++){
 const color={b:0x49240bff,d:0x9b490aff,g:0xe6970bff,y:0xffd139ff,h:0xfff6b3ff}[coin[y][x]];
 if(color)raw.writeUInt32BE(color,1+y*65+4*x);
}
asset('textures/gui/coin.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',h),chunk('IDAT',z.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]));
save('data/clover/loot_tables/blocks/pot.json',{type:'minecraft:block',pools:[{rolls:1,entries:[{type:'minecraft:item',name:'minecraft:gold_ingot',functions:[{function:'minecraft:set_count',count:{type:'minecraft:uniform',min:3,max:7}}]}],conditions:[{condition:'minecraft:survives_explosion'}]}]});
const audioNames=['laugh','patter','stomp','scream','chase','warning','whistle','breath','coins','ending'];
asset('sounds.json',Object.fromEntries(audioNames.map(key=>[key,{sounds:[{name:'clover:'+key,stream:key==='chase'}]}])));
const empty=elements.filter(e=>e.faces.up.texture!=='#gold');
for(const [x,z,w,d] of [[1,1,14,2],[1,13,14,2],[1,3,2,10],[13,3,2,10]]){
 box([x,10,z],[x+w,12,z+d],'rim');empty.push(elements.at(-1));
}
box([3,10,3],[13,10.15,13],'body');empty.push(elements.at(-1));
asset('blockstates/offering_pot.json',{variants:{'':{model:'clover:block/offering_pot'}}});
asset('models/block/offering_pot.json',{parent:'minecraft:block/block',textures:{particle:'minecraft:block/mossy_cobblestone',body:'minecraft:block/polished_blackstone',rim:'minecraft:block/mossy_cobblestone'},elements:empty});
asset('models/item/offering_pot.json',{parent:'clover:block/offering_pot'});
asset('models/item/coin.json',{parent:'minecraft:item/generated',textures:{layer0:'clover:item/coin'}});
for(let ru of [true,false]){
 const file='lang/'+(ru?'ru_ru':'en_us')+'.json';
 const lang=JSON.parse(fs.readFileSync('src/main/resources/assets/clover/'+file));
 lang['item.clover.coin']=ru?'Проклятая монета':'Cursed Coin';
 lang['block.clover.offering_pot']=ru?'Чан для подношений':'Offering Pot';
 asset(file,lang);
}
const grove='clover:hollow';
const features=Array.from({length:11},()=>[]);
features[9]=['minecraft:dark_forest_vegetation'];
save('data/clover/worldgen/biome/hollow.json',{
 has_precipitation:true,temperature:.6,downfall:.9,
 effects:{sky_color:0x34403e,fog_color:0x203530,grass_color:0x294823,foliage_color:0x16341e,water_color:0x234537,water_fog_color:0x172b24,
 particle:{options:{type:'minecraft:spore_blossom_air'},probability:.014},ambient_sound:'minecraft:ambient.crimson_forest.loop'},
 spawners:{},spawn_costs:{},carvers:{},features
});
save('data/clover/dimension_type/hollow.json',{
 ultrawarm:false,natural:true,piglin_safe:false,respawn_anchor_works:false,bed_works:true,has_raids:false,
 has_skylight:true,has_ceiling:false,coordinate_scale:1,ambient_light:.12,logical_height:384,min_y:-64,height:384,
 infiniburn:'#minecraft:infiniburn_overworld',effects:'minecraft:overworld',fixed_time:13000,monster_spawn_light_level:0,monster_spawn_block_light_limit:0
});
save('data/clover/dimension/hollow.json',{type:grove,generator:{type:'minecraft:flat',settings:{
 structure_overrides:[],biome:grove,lakes:false,features:true,layers:[
 {height:1,block:'minecraft:bedrock'},{height:123,block:'minecraft:stone'},{height:3,block:'minecraft:dirt'},{height:1,block:'minecraft:grass_block'}
 ]}}});
for(let key of ['found','more','count','notice','pockets','hundred','paid','circle','hands','seer'])audioNames.push(key);
asset('sounds.json',Object.fromEntries(audioNames.map(key=>[key,{sounds:[{name:'clover:'+key,stream:['chase','seer'].includes(key)}]}])));
for(let ru of [true,false]){
 const file='lang/'+(ru?'ru_ru':'en_us')+'.json';
 const lang=JSON.parse(fs.readFileSync('src/main/resources/assets/clover/'+file));
 lang['entity.clover.seer']=ru?'Мойра':'Moira';
 lang['entity.clover.relic']=ru?'Летящая реликвия':'Flying relic';
 lang['biome.clover.hollow']=ru?'Тихая Роща':'The Hushed Grove';
 asset(file,lang);
}
require('./export-actors.cjs');
