package forest.clover;

import java.util.*;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameRules;

final class Arena {
    final Keeper boss;
    Duel duel;
    final Pack pack=new Pack(this);
    Shadow shadow;
    boolean firstHit;
    int music,transition;
    void change(List<ServerPlayer> players,int ticks){
        transition=ticks;music=0;duel.reset();
        boss.setDeltaMovement(Vec3.ZERO);
        for(var p:players)Director.stop(p);
    }
    final ServerBossEvent bar=new ServerBossEvent(Component.literal("The Red Keeper • A Debt in Gold"),
        BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.PROGRESS);
    int clock;

    final net.minecraft.core.BlockPos center;
    final boolean small;
    boolean contains(net.minecraft.world.entity.Entity e){
        if(!small)return Grove.inside(e)&&(!(e instanceof ServerPlayer p)||Clover.data(p).getInt("step")==5);
        return center.closerThan(e.blockPosition(),e instanceof ServerPlayer?22:14)&&(!(e instanceof ServerPlayer p)||Clover.data(p).getInt("step")==3);
    }
    Arena(Keeper mob,net.minecraft.core.BlockPos pos,boolean shadow){
        center=pos;small=shadow;
        if(small){
            boss=mob;bar.setName(Component.literal("Shadow • Thief of Fortune"));
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(120);boss.setHealth(boss.getMaxHealth());
            bar.setDarkenScreen(true);bar.setColor(BossEvent.BossBarColor.GREEN);
            duel=new Duel(this);this.shadow=new Shadow(this);
            return;
        }
        boss=mob;
        boss.phase(1);duel=new Duel(this);transition=30;
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(360);
        boss.setHealth(boss.getMaxHealth());boss.setPersistenceRequired();
        bar.setDarkenScreen(true);
    }
    void close(){
        for(ServerPlayer p:List.copyOf(bar.getPlayers()))Director.stop(p);
        pack.clear();cleanup();bar.removeAllPlayers();
    }
    void tick(ServerLevel w){
        List<ServerPlayer> players=w.players().stream().filter(p->p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&contains(p)).toList();
        for(ServerPlayer p:List.copyOf(bar.getPlayers()))if(!players.contains(p)){
            bar.removePlayer(p);Director.stop(p);
        }
        if(players.isEmpty()){close();boss.discard();return;}
        for(ServerPlayer p:players)if(!bar.getPlayers().contains(p)){
            bar.addPlayer(p);
            if(small){Director.cue(p,"wager");Quest.chat(p,"§aFollow the sparks. Dodge the gold warning, then strike.");}
            else if(music>0)Director.cue(p,track());
        }
        bar.setProgress(boss.getHealth()/boss.getMaxHealth());
        if(!contains(boss)){
            boss.teleportTo(center.getX()+.5,center.getY(),center.getZ()+.5);
            boss.setDeltaMovement(Vec3.ZERO);
        }
        if(!small){
            float remaining=boss.getHealth()/boss.getMaxHealth();
            if(boss.phase()==1&&firstHit&&clock>=60&&remaining<=2f/3f+.00001f)stage(2,players);
            else if(boss.phase()==2&&remaining<=1f/3f+.00001f)stage(3,players);
        }
        ++clock;
        if(small&&clock%240==0)for(var p:players)Director.cue(p,"wager");
        if(boss.phase()==2&&clock%104==8)for(var p:players)Director.cue(p,"laugh");
        var target=players.stream().min(Comparator.comparingDouble(p->boss.distanceToSqr(p))).orElseThrow();
        if(!small){
            if(transition>0){
                boss.face(target);
                boss.setDeltaMovement(0,boss.getDeltaMovement().y,0);
                if(transition%3==0)duel.ring(boss.position(),Math.max(1,transition*.36),boss.phase()==3?Relic.EMBER:Duel.GOLD);
                if(--transition==0)duel.sound(SoundEvents.BELL_BLOCK, .65f);
                return;
            }
            pack.tick(players);
            if(music++%240==0)for(var p:players)Director.cue(p,track());
            if(clock%6==0)duel.ring(duel.center,15.65,boss.phase()==3?Relic.EMBER:Duel.GOLD);
            if(boss.phase()==2){boss.face(target);juggle(w,target,players);}
            else duel.tick(target,players);
            return;
        }
        shadow.tick(target,players);
    }
    void stage(int phase,List<ServerPlayer> players){
        if(phase==2){
            change(players,20);boss.phase(2);boss.act("juggle3");pack.summon(3);boss.fallDistance=0;
            bar.setName(Component.literal("The Red Keeper • Three Balls"));
            for(var p:players)Quest.chat(p,"Wait for the third throw! Strike while he collects the balls.");
        }
        if(phase==3){
            cleanup();change(players,38);boss.phase(3);boss.act("grow_arms");boss.getNavigation().stop();
            bar.setName(Component.literal("The Red Keeper • Green Fire"));
            bar.setColor(BossEvent.BossBarColor.GREEN);
            duel.w.sendParticles(Relic.EMBER,boss.getX(),65,boss.getZ(),90,.8,.55,.8,.09);
            for(var p:players)Quest.say(p,"hands","Two arms were never enough!",.82f);
            pack.summon(4);
        }
    }
    String track(){return switch(boss.phase()){case 1->"oath";case 2->"wager";default->"wrath";};}

    boolean open;
    int delay=35,held=3,pickup;
    final List<Relic> balls=new ArrayList<>();
    void cleanup(){for(var b:balls)b.discard();balls.clear();}
    void juggle(ServerLevel w,ServerPlayer target,List<ServerPlayer> players){
        Vec3 origin=Vec3.atBottomCenterOf(center);
        if(!open){
            var dir=target.position().subtract(boss.position()).multiply(1,0,1);
            double dist=dir.length();
            if(dist<.01)dir=new Vec3(0,0,1);
            var run=dir.normalize().yRot((float)((dist<6?2.36:dist>10?.78:1.55)*(clock%140<70?1:-1)));
            var toCenter=origin.subtract(boss.position()).multiply(1,0,1);
            if(toCenter.length()>11&&run.dot(toCenter)<1)run=run.add(toCenter.normalize().scale(1.55)).normalize();
            boss.setDeltaMovement(run.x*.345,boss.getDeltaMovement().y,run.z*.345);
            boss.act("juggle"+held);
            if(delay==10)duel.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.7f-held*.24f);
            if(--delay<=0){
                var ball=Clover.RELIC.get().create(w);ball.setOwner(boss);ball.setItem(new ItemStack(Clover.BALL.get()));
                // Same palm pose as the 27-tick cascade at release.
                var forward=dir.normalize();
                ball.start=boss.position().add(forward.scale(1.5275)).add(-forward.z*1.1985,1.8511,forward.x*1.1985);
                ball.flight=-1;
                var offset=target.position().subtract(origin).multiply(1,0,1);
                ball.end=origin.add(offset.normalize().scale(Math.min(11,offset.length()))).add(0,.42,0);
                ball.setPos(ball.start);w.addFreshEntity(ball);balls.add(ball);boss.sound("whistle",1.33f);
                delay=36;
                if(--held==0){
                    duel.sound(SoundEvents.GLASS_BREAK,.58f);
                    open=true;boss.act("run");bar.setColor(BossEvent.BossBarColor.RED);
                    for(var p:players)Clover.message(p,"§cThree throws! Strike now!");
                }else boss.act("juggle"+held);
            }
        }
        for(var b:balls){
            double t=Math.min(1,++b.flight/16.);
            if(b.flight>0&&b.flight<=16){
                if(b.flight%4==0)duel.ring(b.end,1.1,Duel.GOLD);
                var pos=b.start.lerp(b.end,t).add(0,4*t*(1-t),0);
                b.setPos(pos);w.sendParticles(Relic.EMBER,pos.x,pos.y,pos.z,3,.1,.1,.1,.01);
                for(var p:players)if(!b.hit&&p.getBoundingBox().inflate(.65).contains(pos)){strike(p,8);b.hit=true;}
                if(b.flight==16)w.playSound(null,b.blockPosition(),SoundEvents.SLIME_BLOCK_FALL,SoundSource.HOSTILE,1,.65f);
            }
        }
        if(!open)return;
        var b=balls.get(0);
        var delta=b.end.subtract(boss.position()).multiply(1,0,1);
        boss.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));boss.yBodyRot=boss.getYRot();
        if(delta.length()>1.36&&pickup==0){
            boss.act(held==0?"run":"juggle"+held);var v=delta.normalize().scale(Math.min(.4,delta.length()-1.34));
            boss.setDeltaMovement(v.x,boss.horizontalCollision?.45:boss.getDeltaMovement().y,v.z);return;
        }
        boss.setDeltaMovement(0,boss.getDeltaMovement().y,0);
        if(b.flight<16)return;
        boss.act("scoop"+held);
        if(++pickup==10)b.discard();
        if(pickup>=20){
            pickup=0;balls.remove(0).discard();boss.sound("coins",1.25f);
            if(++held==3){open=false;delay=54;bar.setColor(BossEvent.BossBarColor.YELLOW);boss.act("juggle3");}
        }
    }
    final Map<UUID,Integer> hits=new HashMap<>();
    boolean damage(ServerPlayer p,net.minecraft.world.damagesource.DamageSource source,float base){
        float before=p.getHealth()+p.getAbsorptionAmount();
        if(!p.hurt(source,base*1.5f))return false;
        if(p.getHealth()+p.getAbsorptionAmount()<before&&p.isAlive()&&hits.merge(p.getUUID(),1,Integer::sum)>=3){
            hits.remove(p.getUUID());
            Clover.darken(p);
        }
        return true;
    }
    boolean strike(ServerPlayer p,float damage){
        if(damage(p,boss.damageSources().mobAttack(boss),damage)){
            p.knockback(.75,boss.getX()-p.getX(),boss.getZ()-p.getZ());
            boss.sound("stomp",.85f);return true;
        }
        return false;
    }
    void throwGold(ServerLevel world,ServerPlayer target,float angle,boolean fire){
        Relic gold=Clover.RELIC.get().create(world);
        gold.setOwner(boss);
        gold.setItem(new ItemStack(fire?Clover.COIN.get():Items.GOLD_INGOT));
        gold.setPos(boss.getX(),boss.getY()+(fire?1.2:2.1),boss.getZ());
        Vec3 aim=duel.aim.yRot(angle).scale(9).add(0,-.4,0);
        gold.shoot(aim.x,aim.y+aim.lengthSqr()*.004,aim.z,1.42f,0);
        world.addFreshEntity(gold);
    }
    void victory(){
        if(small){duel.ring(boss.position(),2,ParticleTypes.END_ROD);duel.sound(SoundEvents.AMETHYST_BLOCK_CHIME,.69f);boss.smoke();}
        for(ServerPlayer p:List.copyOf(bar.getPlayers())){
            if(!contains(p))continue;
            if(small){
                Clover.data(p).putInt("step",4);Quest.chat(p,"The shadow has fallen. Return to Moira.");continue;
            }
            int gold=15+boss.getRandom().nextInt(21)+Clover.data(p).getInt("stolen");
            if(boss.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)){
                while(gold>0){p.getInventory().placeItemBackInInventory(new ItemStack(Items.GOLD_INGOT,Math.min(64,gold)));gold-=64;}
                p.getInventory().placeItemBackInInventory(new ItemStack(Clover.COIN.get()));
            }
            p.clearFire();p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
            p.getPersistentData().putInt("CloverDawn",65);
            p.getPersistentData().putLong("CloverFall",boss.blockPosition().asLong());
            Clover.finish(p);
            p.getPersistentData().putBoolean("CloverVictor",true);
            p.invulnerableTime=70;
            Director.cue(p,"ending");
        }
        close();
    }
}
