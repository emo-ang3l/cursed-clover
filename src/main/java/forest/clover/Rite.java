package forest.clover;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.*;

final class Rite {
    static final String[] names={"Hat Buckle","Leprechaun's Pipe","Gold Tooth"};
    static Item part(int i){return (i==0?Clover.BUCKLE:i==1?Clover.PIPE:Clover.TOOTH).get();}
    static int next(ServerPlayer p){
        for(int i=0;i<3;i++)if(p.getInventory().countItem(part(i))==0)return i;
        return -1;
    }
    static BlockPos site(BlockPos h,int i){return h.offset(Wood.stones[i][0],1,Wood.stones[i][1]);}
    static boolean collect(ServerPlayer p,BlockPos pos){
        if(p.level().dimension()!=net.minecraft.world.level.Level.OVERWORLD||Clover.data(p).getInt("step")!=1)return false;
        var h=Wood.get(p.serverLevel()).home;if(h==null)return false;
        for(int i=0;i<3;i++)if(site(h,i).closerThan(pos,1.1)){
            if(p.getInventory().countItem(part(i))==0){
                if(!p.getInventory().add(new ItemStack(part(i)))){Quest.chat(p,"Make room in your inventory.");return true;}
                Director.cue(p,"coins");Quest.chat(p,names[i]+" • "+(next(p)<0?"Return to Moira.":"Throw the clover again."));
            }
            return true;
        }
        return false;
    }
    static void kettle(ServerLevel w,BlockPos h){
        var b=h.offset(-2,0,-18);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)w.setBlock(b.offset(x,0,z),Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),2);
        w.setBlock(b.above(),Clover.BREW.get().defaultBlockState(),2);
    }
    static int skip(ServerPlayer p,String name){
        var w=p.serverLevel();
        if(w.dimension()!=net.minecraft.world.level.Level.OVERWORLD&&w.dimension()!=Grove.KEY)return 0;
        var d=Clover.data(p);
        if(name.equals("house")||name.equals("ritual")){
            if(w.dimension()==Grove.KEY){Quest.chat(p,"Leave the circle first.");return 0;}
            if(Wood.find(p)==null)return 0;
            var wood=Wood.get(w);
            while(wood.built<24)wood.generate(w);
            var h=wood.home;
            p.teleportTo(w,h.getX()+4.5,h.getY()+4,h.getZ()+7,180,0);
            if(p.getInventory().countItem(Clover.LEAF.get())==0)p.getInventory().placeItemBackInInventory(new ItemStack(Clover.LEAF.get()));
            if(name.equals("ritual")){
                for(var npc:w.getEntitiesOfClass(Seer.class,new AABB(h).inflate(24)))npc.moveTo(h.offset(-2,4,0),0,0);
                d.putInt("step",1);
                for(int i=0;i<3;i++)if(p.getInventory().countItem(part(i))==0)p.getInventory().placeItemBackInInventory(new ItemStack(part(i)));
                Quest.chat(p,"You have all three relics. Talk to Moira.");
            }
        }else{
            if(p.isCreative()||p.isSpectator()||w.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL){
                Quest.chat(p,"Switch to Survival and choose a difficulty other than Peaceful.");return 0;
            }
            d.putInt("step",5);d.remove("wake");
        }
        p.getPersistentData().remove("CloverVictor");
        if(Clover.progress(p)<0){d.putBoolean("active",true);d.putInt("last",p.getInventory().countItem(Items.GOLD_INGOT));Director.schedule(p);Clover.send(p,false);}
        if(name.equals("house")||name.equals("ritual"))return 1;
        if(w.dimension()!=Grove.KEY)Grove.travel(p);
        else{
            Grove.resetSolo(w,p);
            p.teleportTo(.5,64,-56.5);p.clearFire();p.fallDistance=0;
        }
        if(p.level().dimension()!=Grove.KEY)return 0;
        Grove.tick(p);
        for(var k:p.serverLevel().getEntitiesOfClass(Keeper.class,Grove.ZONE,k->k.arena!=null&&k.isAlive()&&p.getUUID().equals(k.owner))){
            if(!name.equals("dream")){
                int stage=name.equals("phase3")?3:2;
                k.setHealth(k.getMaxHealth()*(4-stage)/3f);
                k.arena.stage(stage,java.util.List.of(p));
                Quest.chat(p,"Test mode • Phase "+stage+". Use /clover dream for a full fight.");
            }
        }
        return 1;
    }
    static void start(ServerPlayer p,Seer npc){
        var wood=Wood.get(p.serverLevel());
        if(wood.home==null||!wood.home.closerThan(npc.blockPosition(),25)){Quest.chat(p,"Throw the clover to find Moira's new cottage.");return;}
        var d=Clover.data(p);npc.moveTo(wood.home.offset(-2,4,0),0,0);d.putInt("step",6);d.putInt("rite",0);
        for(int i=0;i<3;i++){final int index=i;p.getInventory().clearOrCountMatchingItems(s->s.is(part(index)),1,p.inventoryMenu.getCraftSlots());}
        Quest.chat(p,"§bMoira » §fFollow me out back. Keep your distance from the flame.");
    }
    static void tick(ServerPlayer p,BlockPos h){
        var w=p.serverLevel();var d=Clover.data(p);
        
        var list=w.getEntitiesOfClass(Seer.class,new AABB(h).inflate(24));if(list.isEmpty())return;
        var npc=list.stream().min(java.util.Comparator.comparingDouble(e->e.distanceToSqr(Vec3.atBottomCenterOf(h.north(10))))).orElseThrow();
        if(!h.closerThan(p.blockPosition(),40)){npc.act("idle");return;}
        int t=d.getInt("rite")+1;d.putInt("rite",t);
        double z=Math.min(18,Math.max(0,(t-15)*.15));
        double y=Math.min(4,Math.max(0,Math.ceil((9.5-z)*2)/2));
        double x=h.getX()+.5;
        npc.setNoGravity(true);npc.setPos(x-2*Math.max(0,1-t/15.),h.getY()+y,h.getZ()+.5-z);
        float yaw=t<15?-90:t<135?180:90;npc.setYRot(yaw);npc.yBodyRot=yaw;npc.yHeadRot=yaw;
        npc.act(t<135?"walk":t<139?"idle":t<206?"offer":"cast");
        if(t<135)return;
        var b=h.offset(-2,1,-18);
        if(t>=145&&t<=195&&(t-145)%25==0){
            var obj=new ItemEntity(w,x,h.getY()+1.4,b.getZ()+.5,new ItemStack(part((t-145)/25)));
            obj.setDeltaMovement(-.185,.21,0);obj.setNeverPickUp();obj.lifespan=12;w.addFreshEntity(obj);Director.cue(p,"coins");
        }
        w.sendParticles(Relic.EMBER,b.getX()+.5,b.getY()+1,b.getZ()+.5,12,.42,.3,.42,.05);
        if(t==210){
            w.playSound(null,b,net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL,net.minecraft.sounds.SoundSource.VOICE,1,1.4f);
            Quest.chat(p,"§bMoira » §aBy brass, by smoke, by stolen gold, rise from the dark, shadow of old!");Director.cue(p,"whistle");}
        if(t>=210)w.sendParticles(Relic.EMBER,x,h.getY()+1,h.getZ()-18-(t-210)*.375,30,.6,.7,.6,.04);
        if(t>=250){
            d.putInt("step",3);d.putBoolean("summon",true);npc.setNoGravity(false);npc.act("idle");
            Quest.chat(p,"The shadow is here! Enter the circle beyond the cauldron.");Director.cue(p,"laugh");
        }
    }
}


