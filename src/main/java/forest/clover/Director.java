package forest.clover;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.network.PacketDistributor;
import static forest.clover.Clover.*;

final class Director {
    static void cue(ServerPlayer p,String key){
        p.playNotifySound(AUDIO.get(key).get(),SoundSource.HOSTILE,.82f,1);
    }
    static void stop(ServerPlayer p){
        for(String key:new String[]{"chase","warning","oath","wager","wrath"})
            p.connection.send(new ClientboundStopSoundPacket(id(key),SoundSource.HOSTILE));
    }
    static void schedule(ServerPlayer p){
        var d=data(p);
        d.putInt("version",3);
        d.putInt("delay",progress(p)>=LIMIT ? 1800+p.getRandom().nextInt(1201)
            : 900+p.getRandom().nextInt(901));
        d.putInt("ambient",400+p.getRandom().nextInt(501));
    }
    static void retire(ServerPlayer p){
        stop(p);
        var d=data(p);
        d.remove("mob");
        d.remove("hunting");
        schedule(p);
    }
    static void increase(ServerPlayer p,int amount){
        int old=progress(p);
        if(old<0||old>=LIMIT)return;
        var d=data(p);
        d.putInt("gold",Math.min(LIMIT,old+amount));
        send(p,false);
        Quest.stage(p,old,progress(p));
        if(progress(p)>=LIMIT){
            d.putInt("delay",440+p.getRandom().nextInt(461));
            Quest.price(p);
        }
    }
    static void stolen(ServerPlayer p){
        var d=data(p);
        d.putInt("stolen",d.getInt("stolen")+1);
        cue(p,"coins");
    }
    static void warning(ServerPlayer p){
        cue(p,"warning");
        NET.send(PacketDistributor.PLAYER.with(()->p),new Clover.Status(progress(p),false,true));
    }
    static void sleep(ServerPlayer p){
        var d=data(p);
        if(!p.isSleeping()){
            d.remove("bedsideVisit");
            return;
        }
        if(d.getBoolean("bedsideVisit")||p.isCreative()||p.isSpectator()
            ||p.level().getDifficulty()==Difficulty.PEACEFUL)return;
        long now=p.serverLevel().getGameTime();
        if(now<d.getLong("bedsideNext"))return;
        if(Keeper.bedside(p)){
            d.putBoolean("bedsideVisit",true);
            d.putLong("bedsideNext",now+1200);
        }
    }
    static void tick(ServerPlayer p){
        var d=data(p);
        int gold=progress(p);
        if(d.getInt("version")!=3)schedule(p);
        if(d.hasUUID("mob")){
            if(p.serverLevel().getEntity(d.getUUID("mob")) instanceof Keeper k&&k.isAlive()){
                if(gold>=LIMIT&&!k.big()&&!k.decoy&&!k.bedside)k.beginReveal(p);
                return;
            }
            if(d.getBoolean("hunting")){stop(p);cue(p,"ending");}
            d.remove("hunting");d.remove("mob");
        }
        if(p.isSleeping()||p.level().getDifficulty()==Difficulty.PEACEFUL||p.isCreative())return;
        int delay=Math.max(0,d.getInt("delay")-5);
        d.putInt("delay",delay);
        if(gold==LIMIT&&delay==200)warning(p);
        if(delay<=0){
            if(!Keeper.appear(p,false))d.putInt("delay",200);
            return;
        }
        int ambient=d.getInt("ambient")-5;
        d.putInt("ambient",ambient);
        if(ambient>0||delay<200||gold==LIMIT)return;
        d.putInt("ambient",400+p.getRandom().nextInt(501));
        int event=p.getRandom().nextInt(7);
        if(gold>=76&&event==0)warning(p);
        else if(gold>=76&&event==1)Keeper.appear(p,true);
        else if(gold>=56&&event==2){
            cue(p,"breath");
            var behind=p.position().subtract(p.getLookAngle().scale(1.7));
            var item=p.spawnAtLocation(Items.GOLD_NUGGET);
            if(item!=null)item.setPos(behind.x,p.getY()+.3,behind.z);
        }else if(gold>=56&&event==3&&p.level().isNight()&&p.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)){
            for(BlockPos b:BlockPos.betweenClosed(p.blockPosition().offset(-6,-2,-6),p.blockPosition().offset(6,3,6))){
                var state=p.level().getBlockState(b);
                if(state.is(Blocks.TORCH)||state.is(Blocks.WALL_TORCH)){
                    p.level().destroyBlock(b.immutable(),true);
                    cue(p,"breath");return;
                }
            }
        }else{
            var at=p.position().subtract(p.getLookAngle().scale(7));
            p.level().playSound(null,at.x,p.getY(),at.z,AUDIO.get(event%2==0?"laugh":"patter").get(),
                SoundSource.HOSTILE,.86f,gold>=76?.62f:1f);
        }
    }
}





