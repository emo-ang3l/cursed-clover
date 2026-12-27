const fs=require('fs'),id=require('crypto').randomUUID,clone=structuredClone;
const m=JSON.parse(fs.readFileSync('leprechaun_feral_mouth.bbmodel'));
const root='src/main/resources/assets/clover/';
function save(path,o){fs.writeFileSync(root+path+'.json',JSON.stringify(o))}
const pot=JSON.parse(fs.readFileSync(root+'models/block/pot.json'));
pot.textures.gold=pot.textures.particle='minecraft:block/slime_block';
pot.elements=pot.elements.filter(e=>!JSON.stringify(e).includes('#gold'));
const faces=t=>Object.fromEntries(['north','south','east','west','up','down'].map(f=>[f,{texture:t}]));
pot.elements.push({from:[2,10,2],to:[14,11,14],faces:faces('#gold')});
save('models/block/brew',pot);save('blockstates/brew',{variants:{'':{model:'clover:block/brew'}}});
for(const [k,v] of Object.entries({tooth:'gold_nugget',buckle:'golden_horse_armor',pipe:'spyglass'}))
save('models/item/'+k,{parent:'minecraft:item/generated',textures:{layer0:'minecraft:item/'+v}});
for(let lang of ['en_us','ru_ru']){
 const path='lang/'+lang;
 let dic=JSON.parse(fs.readFileSync(root+path+'.json'));
 ['tooth','buckle','pipe','ball'].forEach((k,i)=>dic['item.clover.'+k]=(lang==='ru_ru'?['Золотой зуб','Пряжка шляпы','Трубка лепрекона','Мяч шута']:['Gold Tooth','Hat Buckle','Piper’s Pipe','Jester Ball'])[i]);
 save(path,dic);
}
let shapes=[[5,5,3],[3,5,5],[5,3,5],[4,4,4],[5.16,1.3,3.2],[3.2,1.3,5.16],[4.12,1.3,4.12]];
save('models/item/ball',{parent:'minecraft:block/block',textures:{g:'minecraft:block/green_concrete',b:'minecraft:block/brown_terracotta',particle:'minecraft:block/green_concrete'},elements:shapes.map((a,i)=>({from:a.map(v=>8-v*1.42),to:a.map(v=>8+v*1.42),faces:faces(i>=4?'#b':'#g')}))});
require('./export-actors.cjs');
