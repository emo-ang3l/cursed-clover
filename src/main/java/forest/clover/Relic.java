package forest.clover;

import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

public class Relic extends ThrowableItemProjectile {
    static final DustParticleOptions EMBER=new DustParticleOptions(new Vector3f(.22f,1,.03f),1.6f);
    public Relic(EntityType<? extends Relic> type,Level world){super(type,world);}
    protected Item getDefaultItem(){return Items.GOLD_INGOT;}
    Vec3 start,end;
    int flight;boolean hit;
    boolean leaf(){return getItem().is(Clover.LEAF.get());}
    boolean fire(){return getItem().is(Clover.COIN.get());}
    protected float getGravity(){return leaf()?.03f:.014f;}
    protected boolean canHitEntity(Entity e){return !leaf()&&e instanceof ServerPlayer&&super.canHitEntity(e);}
    public void tick(){
        if(getItem().is(Clover.BALL.get())){
            if(level().isClientSide){setPos(position().add(getDeltaMovement()));}
            else if(!(getOwner() instanceof Keeper k)||k.isRemoved()||k.phase()!=2||tickCount>500)discard();
            return;
        }
        super.tick();
        if(isRemoved())return;
        if(level().isClientSide){
            level().addParticle(leaf()?ParticleTypes.HAPPY_VILLAGER:fire()?EMBER:ParticleTypes.CRIT,getX(),getY(),getZ(),0,.01,0);
            if(fire())level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY(),getZ(),0,.03,0);
        }else if(tickCount>=(leaf()?24:64))resolve();
    }
    protected void onHit(HitResult result){
        if(level().isClientSide||isRemoved())return;
        if(result instanceof EntityHitResult hit&&hit.getEntity() instanceof ServerPlayer p&&getOwner() instanceof Keeper k&&k.isAlive()&&k.arena!=null&&k.arena.contains(p)){
            if(k.arena.damage(p,damageSources().thrown(this,k),fire()?7:5)&&fire())p.setSecondsOnFire(3);
        }
        resolve();
    }
    private void resolve(){
        discard();
    }
}
