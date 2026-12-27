package forest.clover;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.Vec3;

final class Shadow {
    final Arena a;
    final Keeper k;
    final Duel d;
    final Set<UUID> hit=new HashSet<>();
    int tick,round;
    boolean exposed;
    Vec3 mark,origin;
    Shadow(Arena fight){a=fight;k=a.boss;d=a.duel;}

    void tick(ServerPlayer p,List<ServerPlayer> players){
        int t=tick++;
        boolean rush=round%2==1;
        var center=d.center;
        var delta=d.flat(p.position().subtract(k.position()));
        var dir=delta.length()<.05?new Vec3(1,0,0):delta.normalize();
        k.face(p);
        if(a.clock%8==0)d.ring(center,12.7,Relic.EMBER);
        if(t==0){
            hit.clear();exposed=false;k.setGlowingTag(false);k.setInvisible(false);
            a.bar.setColor(BossEvent.BossBarColor.GREEN);
            a.bar.setName(net.minecraft.network.chat.Component.literal("Shadow • Thief of Fortune"));
        }
        if(t<44){
            if(t==18){k.smoke();k.setInvisible(true);k.sound("laugh",1.3f);}
            var run=dir.yRot((float)((rush?-1:1)*(delta.length()>7?.55:delta.length()<4?2.16:1.42)));
            var inward=d.flat(center.subtract(k.position()));
            if(inward.length()>10&&run.dot(inward)<1)run=run.add(inward.normalize().scale(1.7)).normalize();
            k.act("run");
            d.run(run.scale(t<18?.35:.49));
            if(k.horizontalCollision&&k.onGround())k.setDeltaMovement(k.getDeltaMovement().add(0,.42,0));
            if(t%2==0)d.w.sendParticles(Relic.EMBER,k.getX(),k.getY()+.25,k.getZ(),5,.16,.12,.16,.015);
            return;
        }
        if(t==44){
            k.setInvisible(false);k.setGlowingTag(true);k.act("idle_look");
            origin=k.position();
            Vec3 offset=d.flat(p.position().subtract(center));
            mark=center.add(offset.normalize().scale(Math.min(11,offset.length())));
            if(rush){
                var path=d.flat(origin.subtract(center)).add(dir.scale(Math.min(14,delta.length()+3)));
                mark=center.add(path.normalize().scale(Math.min(11,path.length())));
            }
            d.sound(rush?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.BELL_BLOCK,1.6f);
            d.w.sendParticles(ParticleTypes.END_ROD,k.getX(),k.getY()+.8,k.getZ(),22,.3,.5,.3,.04);
        }
        if(t<60){
            d.run(Vec3.ZERO);
            if(t%2==0){
                if(rush)d.line(origin,mark,Duel.GOLD);
                else d.ring(mark,3.2,Duel.GOLD);
            }
            return;
        }
        if(t==60){
            k.act("run");k.sound("whistle",1.36f);
            if(!rush)k.setDeltaMovement(0,.76,0);
        }
        if(!exposed){
            var gap=d.flat(mark.subtract(k.position()));
            d.run(gap.normalize().scale(Math.min(rush?.87:.78,gap.length()*.38)));
            if(rush){
                d.w.sendParticles(Duel.GOLD,k.getX(),k.getY()+.5,k.getZ(),7,.18,.28,.18,.01);
                for(var q:players)if(k.distanceTo(q)<1.9&&hit.add(q.getUUID()))a.strike(q,6);
                if(gap.length()>.55&&t<79)return;
            }else{
                if(t%3==0)d.ring(mark,3.2,Relic.EMBER);
                if((t<=62||!k.onGround())&&t<85)return;
                d.ring(k.position(),3.2,ParticleTypes.SOUL_FIRE_FLAME);
                for(var q:players)if(k.distanceTo(q)<3.2&&a.strike(q,7)){
                    q.setDeltaMovement(d.flat(q.position().subtract(k.position())).normalize().scale(.65).add(0,.45,0));q.hurtMarked=true;
                }
            }
            d.sound(SoundEvents.GLASS_BREAK,.68f);
            exposed=true;tick=86;k.act("idle");
            a.bar.setColor(BossEvent.BossBarColor.RED);
            a.bar.setName(net.minecraft.network.chat.Component.literal("Shadow • Guard Broken"));
        }
        d.run(Vec3.ZERO);
        if(t%3==0)d.w.sendParticles(Duel.GOLD,k.getX(),k.getY()+1.1,k.getZ(),9,.45,.4,.45,.025);
        if(t>=108){tick=0;round++;}
    }
}
