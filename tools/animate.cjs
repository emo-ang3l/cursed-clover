const fs=require('fs'),id=()=>require('crypto').randomUUID(),Z=[0,0,0],I=[[1,0,0],[0,1,0],[0,0,1]],D=Math.PI/180,T=2*Math.PI,{sin,cos,hypot}=Math;
const add=(a,b)=>a.map((x,i)=>x+b[i]),sub=(a,b)=>a.map((x,i)=>x-b[i]),mul=(a,n)=>a.map(x=>x*n),dot=(a,b)=>a.reduce((r,x,i)=>r+x*b[i],0),len=a=>hypot(...a),unit=a=>mul(a,1/(len(a)||1)),cross=([a,b,c],[x,y,z])=>[b*z-c*y,c*x-a*z,a*y-b*x],mv=(A,x)=>A.map(r=>dot(r,x)),tr=A=>A[0].map((_,i)=>A.map(r=>r[i])),mm=(A,B)=>A.map(r=>mv(tr(B),r)),mix=(a,b,t)=>add(a,mul(sub(b,a),t)),cl=x=>Math.min(1,Math.max(0,x)),smooth=x=>cl(x)**2*(3-2*cl(x)),mod=x=>x-Math.floor(x);
function rot(v=Z){let [x,y,z]=mul(v,D);return mm([[cos(z),-sin(z),0],[sin(z),cos(z),0],[0,0,1]],mm([[cos(y),0,sin(y)],[0,1,0],[-sin(y),0,cos(y)]],[[1,0,0],[0,cos(x),-sin(x)],[0,sin(x),cos(x)]]))}
function euler(A){return mul([Math.atan2(A[2][1],A[2][2]),Math.asin(Math.max(-1,Math.min(1,-A[2][0]))),Math.atan2(A[1][0],A[0][0])],1/D)}
function turn(a,b){a=unit(a);b=unit(b);let v=cross(a,b);return tr(I.map(p=>add(add(p,cross(v,p)),mul(cross(v,cross(v,p)),1/(1+dot(a,b))))))}
function sample(arr,t,ease=false){let i=0;while(i<arr.length-1&&arr[i+1][0]<=t)i++;let [x,...a]=arr[i],[y,...b]=arr[i+1]||arr[i],f=cl((t-x)/(y-x||1));return mix(a,b,ease?smooth(f):f)}
const read=f=>JSON.parse(fs.readFileSync('tools/animation-base/leprechaun_'+f+'.bbmodel')),base=read('feral_mouth');
function nodes(b){let o={};function visit(n){let g=b.groups.find(g=>g.uuid==n.uuid);o[g.name]={g,c:n.children.filter(x=>typeof x=='string').map(x=>b.elements.find(e=>e.uuid==x))};n.children.filter(x=>typeof x!='string').forEach(visit)}visit(b.outliner[0]);return o}
let B=nodes(base);
for(let f of ['calm_mouth','feral_mouth','phase2','jester']){
if(f=='calm_mouth')continue;let b=read(f),N=nodes(b),P=n=>N[n].g.origin,j=f=='jester',c=f=='phase2',small=f=='calm_mouth';
if(j)for(let [n,{g,cubes,c:pieces}] of Object.entries(N))if(/Wrist|Digit/.test(n)){g.rotation=Z;g.origin=B[n].g.origin;pieces.forEach((v,i)=>{let e=B[n].c[i];for(let k of ['from','to','rotation','origin','faces'])v[k]=e[k]})}
if(!small&&!j)for(let [n,l] of [['cleave',.9],['land',.75],['leap',1.8],['rush',.85],['volley',1.55]]){let a=structuredClone(b.animations.find(a=>a.name=='grab'));a.name=n;a.length=l;a.uuid=id();a.loop='hold';for(let v of Object.values(a.animators))for(let k of v.keyframes||[]){k.uuid=id();k.time*=l/1.8}b.animations.push(a)}
for(let a of b.animations){
let n=a.name,run=n=='run',step=run||n=='walk',idle=n=='idle',scoop=n.startsWith('scoop'),grow=n=='grow_arms',hit=n=='punch'||n=='cleave',grab=n=='grab',atk=hit||grab||['land','leap','rush','volley'].includes(n);
if(j&&!scoop){a.length=1.35;for(let v of Object.values(a.animators))for(let k of v.keyframes||[])k.time*=1.35/1.4}
if(!small)for(let v of Object.values(a.animators))if(v.keyframes&&/Arm|Elbow|Wrist|Digit|Coat/.test(v.name))v.keyframes=v.keyframes.filter(k=>k.channel!='position');if(grab)a.loop='hold';
let L=a.length,F=Math.round(L*40),tracks={},old={};
for(let [name,{g}] of Object.entries(N)){old[name]={};for(let k of a.animators[g.uuid]?.keyframes||[]){let p=k.data_points[0];(old[name][k.channel]??=[]).push([k.time,+p.x,+p.y,+p.z])}for(let ar of Object.values(old[name]))ar.sort((a,b)=>a[0]-b[0])}
let last={};
for(let i=0;i<=F;i++){
let u=i/F,t=L*u,h=T*u,get=(name,ch='rotation')=>old[name][ch]?sample(old[name][ch],t):Z;
function key(name,v,ch='rotation'){if(!v.every(Number.isFinite))throw Error(n+name);if(ch=='rotation'&&last[name])v=v.map((x,d)=>x+360*Math.round((last[name][d]-x)/360));if(ch=='rotation')last[name]=v;
let [x,y,z]=v.map(x=>String(+x.toFixed(5)));((tracks[name]??={})[ch]??=[]).push({channel:ch,time:+t.toFixed(6),uuid:id(),data_points:[{x,y,z}],color:-1,interpolation:'linear'})}
let motion=get('Motion','position'),coat=get('Coat'),head=get('Head'),wind=0,impact=0,recoil=0,load=0,reach=0;
if(atk){
let peak=hit?(n=='punch'?.45:.60):.60;
let pulse=(start,top,end)=>smooth((t-start)/(top-start))*(1-smooth((t-top)/(end-top)));
wind=pulse(0,peak-.16,peak);impact=pulse(peak-.17,peak,hit?peak+.28:1.28);recoil=pulse(peak,peak+.10,L);
if(n=='land'){wind=0;impact=0;recoil=0;load=sample([[0,.74],[.1,1],[.33,.16],[.48,-.07],[.75,0]],t,true)[0]}
if(n=='leap'||n=='rush'){wind=0;impact=0;recoil=0;load=pulse(0,.32,n=='rush'?.85:.47);reach=smooth((t-.3)/.25)}
if(n=='volley'){wind=0;recoil=0;impact=pulse(.55,.75,1.04)+pulse(1.25,1.45,1.75);reach=1-impact}
motion=[hit?1.1*(wind-impact):0,-.8*wind-.65*impact-1.6*load+.5*reach,-1.7*impact+.65*wind];
coat=[6*wind-10*impact-4*recoil-6*load+6*reach,hit?-25*wind+30*impact+10*recoil:0,hit?-7*wind+9*impact:0];
head=[-5*wind+8*impact-5*load,-coat[1]*.78,4*wind-6*impact];key('Motion',motion,'position');key('Coat',coat);key('Head',head)
}
if(!small&&!c&&!j){coat=add(coat,[-10,0,0]);head=add(head,[8,0,0]);if(atk){tracks.Coat.rotation.pop();tracks.Head.rotation.pop()}key('Coat',coat);if(!idle)key('Head',head)}if((idle||grow)&&!small){let spin=smooth((u-.35)/.31);head=euler(mm(rot(head),rot([0,0,360*spin-9*sin(Math.PI*smooth((u-.24)/.11))])));key('Head',head)}
let bounce=step?(run?.69:.38):j&&!scoop?.31:idle?.07:.21;
let wave=h*(step?2:j&&!scoop?6:idle?3:2)-1.12;
if(step){let y=d=>sample(old.Motion.position,mod(u+d)*L)[1];wave=0;bounce=Math.min(.85,Math.max(0,(y(-.095)-y(0))*.78+.12))}
let lift=bounce*(step?1:(.5+.5*sin(wave))**2)+.55*recoil+.45*load;
key('Hat',[0,lift,.12*lift],'position');key('Hat',add(mul(get('Hat'),.45),[-4*lift+1.3*sin(wave),0,(step?3:1.4)*sin(h-.6)+4*recoil]));
if(small)continue;
let R=rot(coat),pivot=P('Coat'),world=p=>add(motion,add(pivot,mv(R,sub(p,pivot))));
function solve(prefix,s,target,orient){
let A=prefix+'Arm '+s,E=prefix+'Elbow '+s,W=prefix+'Wrist '+s,S=world(P(A)),v=sub(P(E),P(A)),w=sub(P(W),P(E)),x=len(v),y=len(w),dir=unit(sub(target,S)),d=Math.max(Math.abs(x-y)+.05,Math.min(len(sub(target,S)),x+y-.03)),along=(x*x-y*y+d*d)/(2*d),pole=[s*10,1,7],side=unit(sub(pole,mul(dir,dot(dir,pole)))),arm=add(mul(dir,along),mul(side,Math.sqrt(Math.max(0,x*x-along*along)))),fore=sub(mul(dir,d),arm);
let U=turn(v,arm),V=mm(turn(mv(U,w),fore),U);key(A,euler(mm(tr(R),U)));key(E,euler(mm(tr(U),V)));key(W,euler(mm(tr(V),orient)));return add(S,mul(dir,d))
}
let hands={};
for(let prefix of c?['','Extra ']:[''])for(let s of [-1,1]){
let extra=!!prefix,W=prefix+'Wrist '+s,p=P(W),phase=mod(u+(s<0?.5:0)+(extra?.5:0)),swing=step?cl((phase-.54)/.46):0,up=sin(Math.PI*swing)**2;
let curl=0,flex=0,spread=0;
if(j){
let q=mod(u+(s<0?.5:0)),beat=mod(q*3+.5)-.5,dip=Math.exp(-beat*beat*28),angle=51-10*dip+7*sin(T*beat);
let target=[s*(10.3+1.6*cos(T*beat)),19.3-2.2*dip+1.25*sin(T*beat),-15.6+1.3*dip];
if(scoop){let k=smooth(u/.47)*(1-smooth((u-.58)/.42));if(s==1){target=mix(target,[.6,6,-12.5],k);angle=51-102*k;curl=24*k}else target=[-11,19,-15]}
let hand=N[W].c[0],H=rot(hand.rotation),center=mix(hand.from,hand.to,.5);
let oldPose=rot([angle,0,-s*6]),O=mm(oldPose,mm(mm(H,rot([0,180,0])),tr(H)));
let mid=add(hand.origin,mv(H,sub(center,hand.origin))),offset=sub(mid,p);
target=add(target,sub(mv(oldPose,offset),mv(O,offset)));
let wrist=solve(prefix,s,target,O),contact=add(mid,mv(H,[0,0,4.18]));
hands[s]=sub(add(wrist,mv(O,sub(contact,p))),motion);curl=-(curl+10+15*dip);spread=3+6*(1-dip);
}else if(step||idle||atk){
let stride=step?(run?8:5)*(phase<.54?phase/.54-.5:.5-smooth(swing)):0;
let move=step?up*(run?4:2.7):0,extraLift=0,blend=0;
let target=[p[0]+s*(up*.85-(c?0:1.55)),p[1],p[2]+stride*(c?1:.76)+(c?0:1.2)],O=rot([c?11:9,0,0]);
flex=step?sin(swing*T)*10:0;spread=5+3*(1-up);curl=up*26;
if(atk&&!extra){
let active=hit?s==1:1;
if(active){
let pull=c?[s*17,16,-4]:[s*15,25,-1],strike=hit?[s*1.5,c?10:17,c?-24:-24]:[s*5,c?9:16,c?-23:-22];
let neutral=target,loft=[s*13,c?15:24,-15];
target=mix(mix(mix(neutral,pull,wind),strike,impact),loft,reach);
blend=Math.max(wind,impact,reach);curl=hit?52*cl(wind+impact+recoil):55*recoil-14*impact;spread=hit?0:10;O=rot([(c?11:9)*(1-blend)+blend*(hit?40:28),-s*14*impact,s*10*blend]);
}else{target[2]-=2*wind;target[2]+=2*impact}
}
let floor=Infinity;
for(let d=0;d<4;d++){
let name=prefix+'Digit '+s+' '+d,g=P(name),r=[flex+curl*(d==3?.6:1)+(d==3?0:2*d),s*(d-1)*spread,s*(d==3?curl*.38:0)];
if(!step&&!atk)r[0]+=3*sin(3*h+d*.9+s);
key(name,r);
for(let e of N[name].c)for(let l=0;l<8;l++){let point=e.from.map((v,k)=>l>>k&1?e.to[k]:v);point=add(e.origin,mv(rot(e.rotation),sub(point,e.origin)));point=add(g,mv(rot(r),sub(point,g)));floor=Math.min(floor,mv(O,sub(point,p))[1])}
}
target[1]=Math.max(target[1]*blend+(-floor+move+.02)*(1-blend),-floor+.02);solve(prefix,s,target,O);continue;
}
for(let d=0;d<4;d++)key(prefix+'Digit '+s+' '+d,[curl+4*sin(3*h+d*.65+s),s*(d-1)*spread,s*(d==3?curl*.5:0)])
}
if(j){
let count=+n.at(-1);
for(let k=1;k<=3;k++){
let name='Jester ball '+k,q=mod(u+(k-3)/3),s=q<.5?1:-1,r=mod(q*2),air=cl((r-.091)/.818),arc=4*air*(1-air);
let pos=mix(hands[s],hands[-s],air);pos=add(pos,[0,arc*(17+3.1*s),-arc*(2.5+4.4*s)]);
if(scoop)pos=k==count+1?hands[1]:add(hands[-1],[0,6.6*(k-1),0]);
key(name,pos,'position');key(name,[360*u,0,720*u]);key(name,k<=count||(scoop&&k==count+1&&u>=.50)?[1,1,1]:[0,0,0],'scale');
if((i==0&&k==3&&!scoop)||(i==20&&k==1&&scoop))console.log(n,'release',add(pos,motion))
}
}
}
for(let [name,v] of Object.entries(tracks)){let g=N[name].g,an=a.animators[g.uuid]??={name,type:'bone',rotation_global:false,quaternion_interpolation:false};an.keyframes=[...(an.keyframes||[]).filter(k=>!v[k.channel]),...Object.values(v).flat()]}
}
if(!small){
function split(node){
let g=b.groups.find(x=>x.uuid==node.uuid);
for(let ch of node.children)if(typeof ch!='string')split(ch);
if(!g.name.includes('Digit'))return;
let center=e=>add(e.origin,mv(rot(e.rotation),sub(mix(e.from,e.to,.5),e.origin)));
let [near,far]=N[g.name].c.slice().sort((x,y)=>len(sub(center(x),g.origin))-len(sub(center(y),g.origin)));
let tip={...g,uuid:id(),name:g.name.replace('Digit','Tip'),origin:mix(center(near),center(far),.5)};
b.groups.push(tip);node.children=[near.uuid,{uuid:tip.uuid,isOpen:false,children:[far.uuid]}];
for(let a of b.animations){
let ks=a.animators[g.uuid].keyframes.filter(k=>k.channel=='rotation').map(k=>{
let q=k.time/a.length, swing=mod(q+(g.name.includes('-1')?.5:0)+(g.name.startsWith('Extra')?.5:0)),d=+g.name.at(-1),x=+k.data_points[0].x;
let bend=j?Math.min(-3,x*1.18):a.name=='walk'||a.name=='run'?32*sin(Math.PI*cl((swing-.54)/.46))**2: a.name=='idle'?0:Math.min(94,Math.max(0,x*1.7));
return {...k,uuid:id(),data_points:[{x:String(+(bend*(d==3?.7:1)).toFixed(4)),y:'0',z:'0'}]}
});a.animators[tip.uuid]={name:tip.name,type:'bone',rotation_global:false,quaternion_interpolation:false,keyframes:ks}
}
}
split(b.outliner[0])
}
fs.writeFileSync('leprechaun_'+f+'.bbmodel',JSON.stringify(b))
}


