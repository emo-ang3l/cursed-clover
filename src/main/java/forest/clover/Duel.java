package forest.clover;

import java.util.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class Duel {
    static final DustParticleOptions GOLD=new DustParticleOptions(new Vector3f(1,.54f,.06f),1.5f);
    enum Move { CIRCLE, CLEAVE, LEAP, RUSH, VOLLEY, REST }
    final Arena arena;
    final Keeper k;
    final Vec3 center;
    final ServerLevel w;
    final Set<UUID> hit=new HashSet<>();
    Vec3 aim=Vec3.ZERO,mark=Vec3.ZERO,from=Vec3.ZERO;
    Move move=Move.CIRCLE;
    int tick,sequence,side=1,rest,echo;
    boolean beast;
    Duel(Arena a){
        arena=a;k=a.boss;w=(ServerLevel)k.level();center=Vec3.atBottomCenterOf(a.center);
    }
    void sound(SoundEvent event,float pitch){w.playSound(null,k.blockPosition(),event,SoundSource.HOSTILE,1,pitch);}
    void point(Vec3 pos,ParticleOptions type){
        w.sendParticles(type,pos.x,center.y+.32,pos.z,1,.025,.02,.025,.002);
    }
    void ring(Vec3 pos,double r,ParticleOptions type){
        for(int i=0;i<36;i++)point(pos.add(Math.cos(i*Math.PI/18)*r,0,Math.sin(i*Math.PI/18)*r),type);
    }
    void line(Vec3 a,Vec3 b,ParticleOptions type){
        for(int i=0;i<=24;i++)point(a.lerp(b,i/24.),type);
    }
    void run(Vec3 v){
        k.setDeltaMovement(v.x,k.getDeltaMovement().y,v.z);
    }
    Vec3 flat(Vec3 v){return v.multiply(1,0,1);}
    void reset(){move=Move.CIRCLE;tick=sequence=echo=0;hit.clear();}
    void recover(int ticks){move=Move.REST;rest=ticks;tick=0;run(Vec3.ZERO);k.act("idle");}
    void face(){
        k.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
        k.yBodyRot=k.yHeadRot=k.getYRot();
    }
    void begin(Move attack,ServerPlayer p,Vec3 dir){
        move=attack;tick=1;aim=dir;from=k.position();hit.clear();side=-side;
        var offset=flat(p.position().subtract(center));
        mark=center.add(offset.normalize().scale(Math.min(12.5,offset.length())));
        run(Vec3.ZERO);
        switch(move){
            case CLEAVE -> {k.act("cleave");sound(SoundEvents.PLAYER_ATTACK_SWEEP,.52f);}
            case LEAP -> {k.act("leap");sound(SoundEvents.RAVAGER_ROAR,.78f);}
            case RUSH -> {k.act("rush");k.sound("breath",.86f);}
            case VOLLEY -> {k.act("volley");k.sound("coins",.75f);}
            default -> {}
        }
    }
    void tick(ServerPlayer p,List<ServerPlayer> players){
        beast=k.phase()==3;
        Vec3 delta=flat(p.position().subtract(k.position()));
        double distance=delta.length();
        Vec3 dir=distance<.05?new Vec3(0,0,1):delta.normalize();
        int t=tick++;
        var color=beast?Relic.EMBER:GOLD;
        if(echo>0){
            if(echo%3==0)line(from,mark,Relic.EMBER);
            if(--echo==0){
                line(from,mark,ParticleTypes.SOUL_FIRE_FLAME);
                sound(SoundEvents.FIRECHARGE_USE,.6f);
                Vec3 path=flat(mark.subtract(from));
                for(var q:players){
                    Vec3 v=flat(q.position().subtract(from));
                    double s=Math.min(1,Math.max(0,v.dot(path)/Math.max(.01,path.lengthSqr())));
                    if(v.subtract(path.scale(s)).length()<1.45&&q.getY()<center.y+1)arena.strike(q,9);
                }
            }
        }
        switch(move){
            case CIRCLE -> {
                k.face(p);k.act("run");
                var inward=flat(center.subtract(k.position()));
                var v=dir.yRot((float)(side*(distance>7?.42:distance<3?2.19:1.04)));
                if(inward.length()>12&&v.dot(inward)<2)v=v.add(inward.normalize().scale(1.6)).normalize();
                run(v.scale(beast?.49:.36));
                if(t>=(beast?11:18)){
                    int n=sequence++%4;
                    Move next=beast?switch(n){case 0->Move.VOLLEY;case 1,3->Move.RUSH;default->Move.LEAP;}
                        :switch(n){case 1->Move.LEAP;case 3->Move.RUSH;default->distance<5?Move.CLEAVE:Move.RUSH;};
                    begin(next,p,dir);
                }
            }
            case CLEAVE -> {
                face();run(Vec3.ZERO);
                if(t<12&&t%2==0)for(int i=-10;i<=10;i++)point(k.position().add(aim.yRot(i*.108f).scale(4.5)),GOLD);
                if(t==12){
                    sound(SoundEvents.PLAYER_ATTACK_STRONG,.65f);
                    for(var q:players){
                        var d=flat(q.position().subtract(k.position()));
                        if(d.length()<4.6&&d.normalize().dot(aim)>.41)arena.strike(q,11);
                    }
                }
                if(t>=18)recover(15);
            }
            case LEAP -> {
                face();
                double radius=beast?4.6:4;
                if(t%3==0)ring(mark,radius,color);
                if(t==9){k.setDeltaMovement(0,.96,0);k.sound("whistle",.67f);}
                if(t>9){
                    var gap=flat(mark.subtract(k.position()));
                    run(gap.normalize().scale(Math.min(1.12,gap.length()*.33)));
                    if(t>11&&k.onGround()||t>39){
                        k.act("land");sound(SoundEvents.GENERIC_EXPLODE,.64f);
                        ring(k.position(),radius,ParticleTypes.POOF);
                        w.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,k.getX(),k.getY()+.2,k.getZ(),16,1,.1,1,.035);
                        for(var q:players)if(k.distanceTo(q)<radius){
                            Vec3 away=flat(q.position().subtract(k.position())).normalize();
                            if(arena.strike(q,13)){
                                q.setDeltaMovement(away.scale(1.1).add(0,.63,0));q.hurtMarked=true;
                            }
                        }
                        move=Move.REST;tick=0;rest=beast?17:24;run(Vec3.ZERO);
                    }
                }
            }
            case RUSH -> {
                face();int wind=beast?12:17;
                if(t<wind){
                    run(Vec3.ZERO);
                    if(t%3==0)line(from,from.add(aim.scale(14)),color);
                }else{
                    if(t==wind){k.act("run");sound(SoundEvents.ENDER_DRAGON_FLAP,1.35f);}
                    Vec3 v=aim.scale(beast?1.12:.9);
                    run(v);
                    for(var q:players)if(k.distanceTo(q)<2.35&&hit.add(q.getUUID()))arena.strike(q,beast?11:9);
                    if(t>=wind+14||flat(k.position().add(v).subtract(center)).length()>13.6){
                        mark=k.position();echo=beast?15:0;recover(beast?18:20);
                    }
                }
            }
            case VOLLEY -> {
                face();
                var back=aim.scale(-.33);
                run(t<12&&flat(k.position().add(back).subtract(center)).length()<12?back:Vec3.ZERO);
                if(t<15&&t%3==0)for(int i=-2;i<=2;i++)line(k.position(),k.position().add(aim.yRot(i*.31f).scale(7)),Relic.EMBER);
                if(t==15||t==29){
                    sound(SoundEvents.BLAZE_SHOOT,.72f);
                    for(int i=-2;i<=2;i++)arena.throwGold(w,p,i*.31f+(t==15?0:.155f),true);
                }
                if(t>=31)recover(12);
            }
            case REST -> {if(t%4==0)w.sendParticles(ParticleTypes.CRIT,k.getX(),k.getY()+1.6,k.getZ(),6,.55,.25,.55,.02);run(Vec3.ZERO);if(t>=rest){tick=0;move=Move.CIRCLE;}}
        }
    }
}
