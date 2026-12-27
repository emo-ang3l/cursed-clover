const fs=require('fs'),z=require('zlib'),dir='src/main/resources/assets/clover/';
let src=fs.readFileSync('assets.cjs','utf8');
let chunk=eval('('+src.slice(src.indexOf('function chunk('),src.indexOf('const raw='))+')');
let h=Buffer.alloc(13),raw=Buffer.alloc(32*129);
h.writeUInt32BE(32);h.writeUInt32BE(32,4);h[8]=8;h[9]=6;
for(let y=0;y<32;y++)for(let x=0;x<32;x++){
 let a=x-15.5,b=y-14.5,r=Math.hypot(a,b),s=a+b,t=Math.atan2(b,a),c;
 if(Math.hypot(a,b-2)<14.6)c=Math.hypot(a,b-2)>13.5?'391b0d':x%3?'9d4916':'602412';
 if(r<=14.6)c=r>13.6?'50210b':r>12.2?s<-6?'fff6ac':s>6?'c16a16':'ffcb44':r>11.1?'a04a0d':r>10&&Math.cos(24*t)>.1?'ffd568':s<-1?'e59016':'fbb128';
 if(r<10&&((Math.abs(a)-4)**2+(Math.abs(b)-4)**2<=12||Math.abs(a)+Math.abs(b)<6)){
 c=Math.abs(a)+Math.abs(b)>9?'68310d':s<-5?'b7e748':a*b>0?'266235':'19452d';
 if(Math.abs(a)==Math.abs(b))c='85ba2a';
 }
 if(r<2)c='fff4a1';
 if(c)raw.writeUInt32BE(parseInt(c+'ff',16),1+y*129+x*4);
}
fs.writeFileSync(dir+'textures/item/coin.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',h),chunk('IDAT',z.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]));
for(let file of ['assets.cjs',dir+'models/item/coin.json'])fs.writeFileSync(file,fs.readFileSync(file,'utf8').replaceAll('clover:gui/coin','clover:item/coin'));
