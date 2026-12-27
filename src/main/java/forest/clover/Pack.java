package forest.clover;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

final class Pack {
    final Arena fight;
    final List<Keeper> members=new ArrayList<>();
    int age;
    Pack(Arena a){fight=a;}
    void clear(){
        for(var k:members)if(k.isAlive()){k.smoke();k.discard();}
        members.clear();
    }
    void summon(int count){
        clear();age=0;
        var d=fight.duel;
        for(int i=0;i<count;i++){
            double angle=2*Math.PI*(i+.5)/count;
            var at=d.center.add(10*Math.cos(angle),.25,10*Math.sin(angle));
            var k=Clover.KEEPER.get().create(d.w);
            k.leader=fight.boss;k.owner=fight.boss.owner;
            k.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30);
            k.setHealth(30);k.moveTo(at.x,at.y,at.z,0,0);
            k.act("idle_look");k.setGlowingTag(true);
            if(d.w.addFreshEntity(k)){
                members.add(k);
                d.w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,at.x,at.y+.6,at.z,26,.38,.6,.38,.04);
            }
        }
        fight.boss.sound("laugh",1.17f);
    }
    void tick(List<ServerPlayer> players){
        age++;
        var d=fight.duel;
        for(int i=0;i<members.size();i++){
            var k=members.get(i);
            if(!k.isAlive())continue;
            var p=players.stream().min(Comparator.comparingDouble(q->k.distanceToSqr(q))).orElseThrow();
            int t=Math.floorMod(age-i*24,96);
            var toward=d.flat(p.position().subtract(k.position()));
            double dist=toward.length();
            var dir=dist<.02?new Vec3(1,0,0):toward.normalize();
            var inward=d.flat(d.center.subtract(k.position()));
            if(inward.length()>15||Math.abs(k.getY()-64)>5){
                k.setPos(d.center.subtract(inward.normalize().scale(10)));k.smoke();
            }
            k.face(p);
            boolean attack=t<21&&age>15;
            k.setGlowingTag(age<=15||attack&&t<=9);
            if(attack&&t<9){
                k.act("idle");k.setDeltaMovement(0,k.getDeltaMovement().y,0);
                if(t==1)k.sound("patter",1.3f);
                if(t%3==0)d.line(k.position(),k.position().add(dir.scale(Math.min(4,dist))),Duel.GOLD);
                continue;
            }
            if(attack){
                if(t==9)k.setDeltaMovement(dir.scale(.46).add(0,.32,0));
                if(t==17&&dist<1.95&&k.distanceTo(p)<2.35&&k.hasLineOfSight(p)){
                    if(p.hurt(k.damageSources().mobAttack(k),3f))k.sound("coins",1.4f);
                }
                continue;
            }
            double turn=dist>5?.38:dist<3?2.36:1.47;
            var run=dir.yRot((float)(turn*(i%2==0?1:-1)));
            if(inward.length()>12&&run.dot(inward)<2)run=run.add(inward.normalize().scale(1.7)).normalize();
            k.act("run");
            k.setDeltaMovement(run.x*.255,k.horizontalCollision&&k.onGround()?.36:k.getDeltaMovement().y,run.z*.255);
        }
    }
}
