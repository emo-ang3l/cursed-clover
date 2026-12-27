package forest.clover;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import java.util.Random;

final class Grove extends SavedData {
    static final ResourceKey<Level> KEY=ResourceKey.create(Registries.DIMENSION,Clover.id("hollow"));
    static final BlockPos CENTER=new BlockPos(0,64,-68);
    static final int RADIUS=16;
    static final AABB ZONE=new AABB(CENTER).inflate(23,12,23);
    boolean built;
    public CompoundTag save(CompoundTag tag){tag.putBoolean("built",built);return tag;}
    static Grove load(CompoundTag tag){
        Grove g=new Grove();g.built=tag.getBoolean("built");return g;
    }
    static boolean inside(net.minecraft.world.entity.Entity e){
        return e.level().dimension()==KEY&&Math.abs(e.getY()-64)<7&&
            Math.hypot(e.getX()-.5,e.getZ()+67.5)<RADIUS;
    }
    static void travel(ServerPlayer p){
        if(p.isPassenger())p.stopRiding();
        var root=p.getPersistentData();
        if(p.level().dimension()==KEY){
            var home=p.getServer().overworld();
            BlockPos pos=root.contains("CloverHome")?BlockPos.of(root.getLong("CloverHome")):home.getSharedSpawnPos();
            home.getChunkAt(pos);
            for(int i=0;i<320&&pos.getY()<home.getMaxBuildHeight()-2;i++){
                if(home.isEmptyBlock(pos)&&home.isEmptyBlock(pos.above()))break;
                pos=pos.above();
            }
            p.clearFire();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);Director.stop(p);
            p.teleportTo(home,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            p.fallDistance=0;
            return;
        }
        ServerLevel w=p.getServer().getLevel(KEY);
        if(w==null){Quest.chat(p,"The dream is unavailable. Check your world settings.");return;}
        root.putLong("CloverHome",p.blockPosition().asLong());
        if(Clover.progress(p)>=0)Director.retire(p);
        var grove=w.getDataStorage().computeIfAbsent(Grove::load,Grove::new,"clover_hollow");
        if(!grove.built){
            grove.build(w);
            grove.built=true;grove.setDirty();
        }
        resetSolo(w,p);
        decorate(w);
        p.teleportTo(w,.5,64,-56.5,180,0);p.fallDistance=0;
        Quest.chat(p,"Dream • Cross the gold circle to wake up.");
    }
    static void resetSolo(ServerLevel w,ServerPlayer p){
        if(w.players().stream().anyMatch(q->q!=p&&q.isAlive()&&!q.isSpectator()&&inside(q)&&Clover.data(q).getInt("step")==5))return;
        for(var k:w.getEntitiesOfClass(Keeper.class,ZONE,k->k.arena!=null||k.leader!=null))k.discard();
        for(var r:w.getEntitiesOfClass(Relic.class,ZONE,r->!r.leaf()))r.discard();
    }
    static void decorate(ServerLevel w){
        for(int x=-16;x<=16;x++)for(int z=-16;z<=16;z++){
            double r=Math.hypot(x,z);
            if(r>16)continue;
            var at=CENTER.offset(x,0,z);
            var floor=w.getBlockState(at.below());
            if(!floor.is(Blocks.GRASS_BLOCK)&&!floor.is(Blocks.PODZOL)&&!floor.is(Blocks.COARSE_DIRT))continue;
            double petals=5.8+3.1*Math.cos(4*Math.atan2(x,z));
            boolean edge=Math.abs(r-petals)<.55||Math.abs(r-14.5)<.44;
            if(edge||r<1.6){
                var block=(x*x+z*z)%5==0?Blocks.SHROOMLIGHT:Blocks.GILDED_BLACKSTONE;
                w.setBlock(at.below(),block.defaultBlockState(),2);
                if(w.getBlockState(at).is(Blocks.SNOW))w.setBlock(at,Blocks.AIR.defaultBlockState(),2);
            }
        }
    }
    static void tick(ServerPlayer p){
        var w=p.serverLevel();
        var root=p.getPersistentData();
        int dawn=root.getInt("CloverDawn");
        if(dawn>0&&root.getBoolean("CloverVictor")){
            var pos=BlockPos.of(root.getLong("CloverFall"));
            p.clearFire();p.fallDistance=0;
            if(dawn==65){
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(8,36,14));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(net.minecraft.network.chat.Component.literal("§6CURSE BROKEN")));
                w.playSound(null,pos,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK,net.minecraft.sounds.SoundSource.HOSTILE,1,.55f);
            }
            double radius=(65-dawn)*.24;
            for(int i=0;i<48;i++){
                double angle=i*Math.PI/24;
                w.sendParticles(Duel.GOLD,pos.getX()+.5+radius*Math.sin(angle),64.4,pos.getZ()+.5+radius*Math.cos(angle),1,.1,.25,.1,.02);
            }
            w.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,pos.getX()+.5,65,pos.getZ()+.5,15,.55,1,.55,.09);
            root.putInt("CloverDawn",dawn-5);
            if(dawn>5)return;
            root.remove("CloverFall");
            Quest.chat(p,"The debt is paid. You wake with the Keeper's gold.");
        }
        if(!inside(p)||Clover.data(p).getInt("step")!=5||p.getPersistentData().getBoolean("CloverVictor")||w.getDifficulty()==Difficulty.PEACEFUL){travel(p);return;}
        if(p.isCreative()||p.isSpectator()||w.getDifficulty()==Difficulty.PEACEFUL||
            p.getPersistentData().getBoolean("CloverVictor"))return;
        if(!w.getEntitiesOfClass(Keeper.class,ZONE,k->k.arena!=null&&k.isAlive()).isEmpty())return;
        Keeper boss=Clover.KEEPER.get().create(w);
        boss.moveTo(.5,64,-67.5,0,0);
        boss.owner=p.getUUID();
        boss.transform();
        boss.arena=new Arena(boss,CENTER,false);
        w.addFreshEntity(boss);
        Quest.say(p,"circle","You stepped into my circle.",.88f);
    }
    private void put(ServerLevel w,int x,int y,int z,Block block){
        w.setBlock(new BlockPos(x,y,z),block.defaultBlockState(),2);
    }
    private void build(ServerLevel w){
        Random rng=new Random(w.getSeed());
        // Clear only the quest location on its first visit.
        for(int x=-21;x<=21;x++)for(int z=-89;z<=10;z++){
            double r=Math.hypot(x,z+68);
            boolean cottage=Math.abs(x)<=8&&z>=-11;
            boolean road=Math.abs(x)<=3&&z>=-50&&z<-8;
            if(r>19&&!cottage&&!road)continue;
            for(int y=64;y<=84;y++){
                var pos=new BlockPos(x,y,z);
                if(!w.isEmptyBlock(pos))w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }
            Block soil=Blocks.GRASS_BLOCK;
            if(r<17&&rng.nextInt(7)==0)soil=Blocks.PODZOL;
            if(r>=15.8&&r<=16.9)soil=rng.nextBoolean()?Blocks.MOSSY_STONE_BRICKS:Blocks.CRACKED_STONE_BRICKS;
            if(Math.abs(x)<2&&z>=-51&&z<0)soil=rng.nextBoolean()?Blocks.COARSE_DIRT:Blocks.ROOTED_DIRT;
            put(w,x,63,z,soil);
        }
        for(int z=-12;z>=-52;z-=5){
            int x=(z%2==0?2:-2);
            put(w,x,64,z,Blocks.DARK_OAK_FENCE);
            put(w,x,65,z,Blocks.SOUL_LANTERN);
        }
        for(int i=0;i<12;i++){
            double angle=(i+.5)*Math.PI/6;
            int x=(int)Math.round(17*Math.sin(angle)),z=-68+(int)Math.round(17*Math.cos(angle));
            int height=3+rng.nextInt(3);
            for(int y=0;y<height;y++)put(w,x,64+y,z,y==0?Blocks.CHISELED_STONE_BRICKS:Blocks.MOSSY_COBBLESTONE);
            put(w,x,64+height,z,Blocks.SOUL_LANTERN);
        }
        for(int[] stain:new int[][]{{6,-65},{-8,-74},{2,-79},{-4,-59}}){
            for(int k=0;k<4;k++)put(w,stain[0]+rng.nextInt(3),63,stain[1]+rng.nextInt(2),k==0?Blocks.NETHER_WART_BLOCK:Blocks.RED_TERRACOTTA);
            put(w,stain[0],64,stain[1],Blocks.RED_CARPET);
        }
        for(int z=-15;z>-50;z-=7){
            int x=rng.nextBoolean()?3:-3;
            put(w,x,64,z,Clover.POT.get());
        }
    }
}




