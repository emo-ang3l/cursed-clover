package forest.clover;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import java.util.UUID;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;

public class Keeper extends Monster {
    private static final EntityDataAccessor<Boolean> FERAL=SynchedEntityData.defineId(Keeper.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> ACTION=SynchedEntityData.defineId(Keeper.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(Keeper.class,EntityDataSerializers.INT);
    Arena arena;
    Keeper leader;
    int phase(){return entityData.get(PHASE);}
    void phase(int n){entityData.set(PHASE,n);}
    UUID owner;
    int actionStart,attacks,age;
    boolean noticed,decoy,illusion,alert,chasing,bedside;
    int duration,reveal,unseen,stuck,restUntil,distracted,doorHits,nextTrack;
    BlockPos lastSeen,obstacle,chest;
    Vec3 previous;
    ItemEntity lure;
    public Keeper(EntityType<? extends Monster> type,Level world){
        super(type,world);
        xpReward=0;
        setMaxUpStep(1);
        navigation.setCanFloat(true);
        goalSelector.addGoal(0,new net.minecraft.world.entity.ai.goal.FloatGoal(this));
        ((GroundPathNavigation)navigation).setCanOpenDoors(true);
    }
    static AttributeSupplier.Builder attributes(){
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,50)
            .add(Attributes.MOVEMENT_SPEED,.39).add(Attributes.FOLLOW_RANGE,48)
            .add(Attributes.KNOCKBACK_RESISTANCE,.5);
    }
    protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(PHASE,0);entityData.define(FERAL,false);entityData.define(ACTION,"idle");
    }
    public boolean big(){return entityData.get(FERAL);}
    public String action(){return entityData.get(ACTION);}
    public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(FERAL.equals(key)||PHASE.equals(key))refreshDimensions();
        if(ACTION.equals(key))actionStart=tickCount;
    }
    public EntityDimensions getDimensions(Pose pose){
        if(phase()==3)return EntityDimensions.scalable(2.6f,1.8f);
        if(phase()>0)return EntityDimensions.scalable(1.65f,3.35f);
        return big()?EntityDimensions.scalable(.72f,1.95f):super.getDimensions(pose);
    }
    void act(String name){
        if(!name.equals(action())){entityData.set(ACTION,name);actionStart=tickCount;}
    }
    void sound(String key,float pitch){
        playSound(Clover.AUDIO.get(key).get(),1,pitch);
    }
    void transform(){
        if(big())return;
        entityData.set(FERAL,true);age=0;decoy=false;reveal=0;navigation.stop();act("idle");
        sound("scream",.7f);
        smoke();
    }
    void smoke(){
        ((ServerLevel)level()).sendParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1,getZ(),24,.48,.7,.48,.02);
    }
    static boolean appear(ServerPlayer p,boolean illusion){
        ServerLevel world=p.serverLevel();
        var d=Clover.data(p);
        int score=Clover.progress(p);
        boolean hunt=score>=Clover.LIMIT;
        Keeper mob=Clover.KEEPER.get().create(world);
        if(mob==null)return false;
        mob.owner=p.getUUID();
        mob.illusion=illusion;
        mob.decoy=hunt&&p.getRandom().nextInt(4)==0;
        mob.entityData.set(FERAL,illusion||(hunt&&!mob.decoy));
        mob.duration=hunt?800+mob.random.nextInt(1001):500+mob.random.nextInt(400);
        boolean window=!hunt&&!illusion&&score>=56&&world.isNight();
        double back=Math.atan2(-p.getLookAngle().z,-p.getLookAngle().x);
        for(int i=0;i<32;i++){
            boolean atWindow=window&&i<12;
            double angle=hunt&&i<22?back+(mob.random.nextDouble()-.5)*2.6:mob.random.nextDouble()*Math.PI*2;
            double radius=atWindow?4+mob.random.nextInt(6):hunt?14+mob.random.nextInt(11):8+mob.random.nextInt(11);
            var base=BlockPos.containing(p.getX()+Math.cos(angle)*radius,p.getY(),p.getZ()+Math.sin(angle)*radius);
            if(!world.hasChunkAt(base))continue;
            for(int y=4;y>=-5;y--){
                var pos=base.above(y);
                if(!world.getBlockState(pos.below()).isSolidRender(world,pos.below())||!world.getFluidState(pos).isEmpty())continue;
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                if(!world.noCollision(mob))continue;
                if(hunt&&p.getLookAngle().dot(mob.position().subtract(p.position()).normalize())>0&&p.hasLineOfSight(mob))continue;
                var hit=mob.ray(p.getEyePosition());
                if(atWindow&&!mob.glass(hit.getBlockPos()))continue;
                if(!atWindow&&!illusion&&i<20){
                    Path path=mob.navigation.createPath(p,1);
                    if(path==null||!path.canReach())continue;
                }
                mob.face(p);
                if(!world.addFreshEntity(mob))return false;
                d.putUUID("mob",mob.getUUID());
                if(!illusion)Director.schedule(p);
                if(hunt){
                    Quest.price(p);
                    d.putBoolean("hunting",true);
                    Director.cue(p,mob.decoy?"whistle":"breath");
                    mob.lastSeen=p.blockPosition();
                    if(!mob.decoy)mob.sound("stomp",.69f);
                }else if(!illusion){
                    mob.act(mob.random.nextBoolean()?"idle_look":"idle_flowers");
                    mob.sound(mob.random.nextBoolean()?"whistle":"laugh",1);
                    if(score>=36&&mob.random.nextBoolean())mob.findChest(p);
                }
                return true;
            }
        }
        return false;
    }
    static boolean bedside(ServerPlayer p){
        var world=p.serverLevel();
        var d=Clover.data(p);
        Keeper mob=Clover.KEEPER.get().create(world);
        if(mob==null)return false;
        mob.owner=p.getUUID();
        mob.bedside=true;
        mob.duration=240;
        var bed=p.getSleepingPos().orElse(p.blockPosition());
        for(int i=0;i<32;i++){
            double angle=mob.random.nextDouble()*Math.PI*2;
            double radius=1.5+mob.random.nextDouble()*2;
            var base=BlockPos.containing(bed.getX()+.5+Math.cos(angle)*radius,bed.getY(),bed.getZ()+.5+Math.sin(angle)*radius);
            if(!world.hasChunkAt(base))continue;
            for(int y=1;y>=-1;y--){
                var pos=base.above(y);
                if(!world.getBlockState(pos.below()).isSolidRender(world,pos.below())||!world.getFluidState(pos).isEmpty())continue;
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                if(!world.noCollision(mob)||!p.hasLineOfSight(mob))continue;
                mob.face(p);mob.act("idle_look");
                if(!world.addFreshEntity(mob))return false;
                if(d.hasUUID("mob")&&world.getEntity(d.getUUID("mob")) instanceof Keeper previous)previous.discard();
                Director.stop(p);d.remove("hunting");
                d.putUUID("mob",mob.getUUID());
                Director.schedule(p);
                mob.sound("laugh",1.24f);
                return true;
            }
        }
        return false;
    }
    public boolean shouldBeSaved(){return false;}
    public boolean removeWhenFarAway(double distance){return false;}
    void face(Player p){
        setYRot((float)Math.toDegrees(Math.atan2(getX()-p.getX(),p.getZ()-getZ())));
        yBodyRot=getYRot();yHeadRot=getYRot();
    }
    private void vanish(){smoke();discard();}
    void beginReveal(ServerPlayer p){
        if(reveal!=0||illusion)return;
        reveal=age+38;
        navigation.stop();face(p);act("reveal");
        Director.schedule(p);
        Clover.data(p).putBoolean("hunting",true);
        Director.cue(p,"breath");
    }
    private net.minecraft.world.phys.BlockHitResult ray(Vec3 end){
        return level().clip(new ClipContext(getEyePosition(),end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
    }
    private boolean glass(BlockPos pos){
        var state=level().getBlockState(pos);
        return state.is(Tags.Blocks.GLASS)||state.is(Tags.Blocks.GLASS_PANES);
    }
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel world)||!isAlive())return;
        if(leader!=null){
            if(!leader.isAlive()||leader.arena==null||!leader.arena.pack.members.contains(this))discard();
            return;
        }
        if(arena!=null){arena.tick(world);return;}
        if(owner==null){discard();return;}
        Player target=world.getPlayerByUUID(owner);
        if(!(target instanceof ServerPlayer p)||!p.isAlive()||Clover.progress(p)<0||
            !Clover.data(p).hasUUID("mob")||!getUUID().equals(Clover.data(p).getUUID("mob"))||distanceTo(p)>62||p.isCreative()||p.isSpectator()){
            discard();return;
        }
        age++;
        if(illusion){face(p);if(age>=32)vanish();return;}
        if(age%10==0){
            if(previous!=null&&position().distanceToSqr(previous)<.05&&!navigation.isDone())stuck++;
            else stuck=0;
            previous=position();
            if(stuck>=2){navigation.stop();stuck=0;nextTrack=0;}
        }
        if(!big()&&(bedside||Clover.progress(p)>=36))openDoor();
        if(bedside){
            if(age>duration){vanish();return;}
            if(age<16){face(p);return;}
            if(age==16){act("spotted_flee");sound("patter",1.15f);}
            if(age<30)return;
            if(navigation.isDone()&&age>=nextTrack){escape(p);nextTrack=age+10;}
            act(navigation.isDone()?"idle_look":"run");
            if(age%10==0&&getDeltaMovement().horizontalDistanceSqr()>.001&&onGround())sound("patter",1.15f);
            if(age>90&&(!p.hasLineOfSight(this)||navigation.isDone()))vanish();
            return;
        }
        if(p.isSleeping()||age>duration){vanish();return;}
        if(reveal>0){
            face(p);
            if(age>=reveal){
                duration=800+random.nextInt(1001);
                lastSeen=p.blockPosition();
                transform();
            }
            return;
        }
        if(decoy){
            face(p);
            if(distanceTo(p)<6||age>200)beginReveal(p);
            else if(age>70&&age%20==0)navigation.moveTo(p,.75);
            return;
        }
        if(big())hunt(p);else stalk(p);
        boolean moving=getDeltaMovement().horizontalDistanceSqr()>.001&&onGround();
        if(moving&&tickCount%(big()?8:10)==0){
            sound(big()?"stomp":"patter",.9f+random.nextFloat()*.22f);
            if(!big())world.sendParticles(ParticleTypes.HAPPY_VILLAGER,getX(),getY()+.07,getZ(),2,.13,.01,.13,.01);
        }
    }
    private void findChest(ServerPlayer p){
        var center=p.chunkPosition();
        var world=p.serverLevel();
        for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
            if(!world.hasChunk(x,z))continue;
            for(var be:world.getChunk(x,z).getBlockEntities().values()){
                if(be instanceof ChestBlockEntity box&&box.getBlockPos().closerThan(p.blockPosition(),12)
                    &&!box.saveWithoutMetadata().contains("LootTable")&&box.countItem(Items.GOLD_INGOT)>0){
                    chest=box.getBlockPos();return;
                }
            }
        }
    }
    private boolean travel(BlockPos target,double speed){
        Path path=navigation.createPath(target,1);
        return path!=null&&path.canReach()&&path.getNodeCount()>1&&navigation.moveTo(path,speed);
    }
    private boolean escape(Player p){
        double away=Math.atan2(getZ()-p.getZ(),getX()-p.getX());
        Path best=null;
        double score=-1000;
        for(int i=0;i<12;i++){
            double angle=away+(random.nextDouble()-.5)*(i<7?2.8:6.28);
            int length=i<8?6+random.nextInt(9):3+random.nextInt(4);
            BlockPos base=BlockPos.containing(getX()+Math.cos(angle)*length,getY(),getZ()+Math.sin(angle)*length);
            if(!level().hasChunkAt(base))continue;
            for(int y=3;y>=-4;y--){
                BlockPos goal=base.above(y);
                if(!level().isEmptyBlock(goal)||!level().isEmptyBlock(goal.above())||!level().getBlockState(goal.below()).isSolidRender(level(),goal.below()))continue;
                Path path=navigation.createPath(goal,0);
                if(path==null||!path.canReach()||path.getNodeCount()<3)continue;
                boolean hidden=level().clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(goal).add(0,.6,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS;
                double value=p.position().distanceTo(Vec3.atCenterOf(goal))+(hidden?14:0)-path.getNodeCount()*.2;
                if(value>score){best=path;score=value;}
                break;
            }
        }
        return best!=null&&navigation.moveTo(best,1.35);
    }
    private void openDoor(){
        if(age%10==0&&ForgeEventFactory.getMobGriefingEvent(level(),this)){
            var path=navigation.getPath();
            if(path!=null&&!path.isDone()){
                var pos=path.getNextNodePos();
                var state=level().getBlockState(pos);
                if(state.is(BlockTags.WOODEN_DOORS)&&pos.closerThan(blockPosition(),2)&&state.getBlock() instanceof DoorBlock door)
                    door.setOpen(this,level(),state,pos,true);
            }
        }
    }
    private void stalk(ServerPlayer p){
        var toward=getEyePosition().subtract(p.getEyePosition()).normalize();
        boolean visible=p.hasLineOfSight(this);
        if(!noticed&&age>16&&p.getLookAngle().dot(toward)>.947&&visible){
            noticed=true;navigation.stop();face(p);act("spotted_flee");sound("laugh",1.24f);
            restUntil=age+18;nextTrack=0;
        }
        if(noticed){
            if(age<restUntil){face(p);return;}
            if(age>restUntil+16&&!visible){vanish();return;}
            if(navigation.isDone()&&age>=nextTrack){
                escape(p);nextTrack=age+12;
            }
            act(navigation.isDone()?"idle_look":"run");
            return;
        }
        if(chest!=null&&age>45){
            if(chest.closerThan(blockPosition(),2.5)){
                if(level().getBlockEntity(chest) instanceof ChestBlockEntity box&&ray(Vec3.atCenterOf(chest)).getBlockPos().equals(chest)&&Clover.steal(box)){
                    Director.stolen(p);sound("laugh",1);
                }
                chest=null;
            }else if(age%30==0&&!travel(chest,.9))chest=null;
        }else if(age%120==0){
            double angle=random.nextDouble()*Math.PI*2;
            int radius=Clover.progress(p)>=56?4:10;
            travel(BlockPos.containing(p.getX()+Math.sin(angle)*radius,p.getY(),p.getZ()+Math.cos(angle)*radius),random.nextBoolean()?1.22:.73);
        }
        if(age==108&&random.nextInt(4)==0)spawnAtLocation(Items.GOLD_INGOT);
        if(navigation.isDone()){
            face(p);
            if(action().equals("walk")||action().equals("run"))act("idle_look");
        }else act(getDeltaMovement().horizontalDistanceSqr()>.035?"run":"walk");
    }
    private boolean breakable(BlockPos pos){
        var state=level().getBlockState(pos);
        return (state.is(BlockTags.WOODEN_DOORS)&&!state.getValue(DoorBlock.OPEN))||
            (glass(pos)&&state.getDestroySpeed(level(),pos)>=0&&state.getDestroySpeed(level(),pos)<3);
    }
    private boolean breach(ServerPlayer p){
        if(!ForgeEventFactory.getMobGriefingEvent(level(),this))return false;
        BlockPos target=obstacle;
        if(target==null){
            var path=navigation.getPath();
            if(path!=null&&!path.isDone()){
                for(int i=path.getNextNodeIndex();i<Math.min(path.getNodeCount(),path.getNextNodeIndex()+3);i++){
                    var b=path.getNodePos(i);
                    if(breakable(b)&&position().distanceToSqr(Vec3.atCenterOf(b))<5.4){target=b;break;}
                }
            }
            if(target==null){
                var hit=ray(p.getEyePosition());
                if(hit.getType()==HitResult.Type.BLOCK&&breakable(hit.getBlockPos())&&hit.getLocation().distanceToSqr(getEyePosition())<6.25)
                    target=hit.getBlockPos();
            }
            if(target==null)return false;
            obstacle=target.immutable();doorHits=0;navigation.stop();act("idle");
        }
        if(!breakable(target)||!target.closerThan(blockPosition(),3)||!ray(Vec3.atCenterOf(target)).getBlockPos().equals(target)&&
            !ray(Vec3.atCenterOf(target)).getBlockPos().equals(target.above())){
            obstacle=null;act("idle");return false;
        }
        setYRot((float)Math.toDegrees(Math.atan2(getX()-target.getX()-.5,target.getZ()+.5-getZ())));
        int frame=doorHits++%22;
        if(frame==0)act("punch");
        if(frame==21)act("idle");
        if(frame==9){
            boolean pane=glass(target);
            level().levelEvent(1019,target,0);
            if(pane||doorHits>=54){
                level().destroyBlock(target,true,this);
                obstacle=null;act("idle");nextTrack=0;
            }
        }
        return true;
    }
    private boolean distracted(ServerPlayer p){
        if(age<distracted)return true;
        if(lure==null&&age%10==0){
            for(var item:level().getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(9),
                e->e.getItem().is(Items.GOLD_INGOT)&&e.getOwner()==p&&e.isAlive()&&e.tickCount<200)){
                if(hasLineOfSight(item)&&(distanceTo(item)<2||travel(item.blockPosition(),1.1))){
                    lure=item;restUntil=age+80;break;
                }
            }
        }
        if(lure==null)return false;
        if(!lure.isAlive()||age>restUntil||!lure.getItem().is(Items.GOLD_INGOT)){
            lure=null;return false;
        }
        if(distanceTo(lure)<2&&hasLineOfSight(lure)){
            ItemStack stack=lure.getItem().copy();
            var debt=Clover.data(p);
            int taken=Math.min(stack.getCount(),Quest.fee(p)-debt.getInt("paid"));
            stack.shrink(taken);
            debt.putInt("paid",debt.getInt("paid")+taken);
            debt.putInt("stolen",debt.getInt("stolen")+taken);
            if(stack.isEmpty())lure.discard();else lure.setItem(stack);
            lure=null;navigation.stop();act("idle");Director.cue(p,"coins");
            if(debt.getInt("paid")>=Quest.fee(p)){
                debt.putInt("bargains",debt.getInt("bargains")+1);
                debt.remove("paid");Director.retire(p);
                Quest.say(p,"paid","Next time you'll pay more.",.91f);
                Quest.chat(p,"Next price: "+Quest.fee(p)+" ingots.");
                vanish();
            }else{
                Quest.price(p);
                distracted=age+12;
            }
        }else act(navigation.isDone()?"idle":"walk");
        return true;
    }
    private void hunt(ServerPlayer p){
        double distance=distanceTo(p);
        if(age<35){face(p);return;}
        if(obstacle!=null){breach(p);return;}
        if(action().equals("grab")||action().equals("punch")){
            boolean grab=action().equals("grab");
            int time=tickCount-actionStart;
            if(time==(grab?12:9)&&distance<3.6&&hasLineOfSight(p)){
                if(grab){
                    Clover.send(p,true);
                    Director.cue(p,"scream");
                }
                p.hurt(damageSources().mobAttack(this),grab?9:6);
                if(!grab)p.knockback(.75,getX()-p.getX(),getZ()-p.getZ());
            }
            if(grab&&time>=28)vanish();
            else if(!grab&&time>=21)act("idle");
            return;
        }
        if(distracted(p))return;
        boolean sees=hasLineOfSight(p);
        if(sees){
            lastSeen=p.blockPosition();unseen=0;
            if(!alert){alert=true;sound("scream",.74f);}
        }else unseen++;
        if(alert&&unseen<100){
            if(!chasing||age>=restUntil){
                Director.cue(p,"chase");chasing=true;restUntil=age+480;
            }
        }else if(chasing){
            Director.stop(p);chasing=false;
        }
        if(sees&&distance<2.8){
            navigation.stop();face(p);act(attacks++==0?"punch":"grab");return;
        }
        if(breach(p))return;
        if(unseen>100&&unseen%160<35){navigation.stop();act("idle");return;}
        if(age>=nextTrack){
            nextTrack=age+12;
            boolean sprint=alert&&unseen<80&&distance>4;
            if(unseen>90&&lastSeen!=null&&lastSeen.closerThan(blockPosition(),3)){
                if(navigation.isDone()){
                    var spot=net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(this,8,3);
                    if(spot!=null)travel(BlockPos.containing(spot),.7);
                }
            }else if(lastSeen!=null){
                Path path=navigation.createPath(lastSeen,0);
                if(path!=null&&path.getNodeCount()>1)navigation.moveTo(path,sprint?1.18:.74);
                else if(navigation.isDone()){
                    var spot=net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosTowards(this,7,3,Vec3.atCenterOf(lastSeen),Math.PI/2);
                    if(spot!=null)travel(BlockPos.containing(spot),.74);
                }
            }
            act(navigation.isDone()?"idle":sprint?"run":"walk");
        }
        if(navigation.isDone())act("idle");
    }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        if(leader!=null){
            if(source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)||source.getEntity() instanceof Keeper)return false;
            if(leader.arena==null||!(source.getEntity() instanceof Player p)||!leader.arena.contains(p))return false;
            return super.hurt(source,amount);
        }
        if(arena!=null){
            if(source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)||!arena.contains(this)||source.getEntity() instanceof Player p&&!arena.contains(p))return false;
            if(arena.transition>0||phase()==2&&!arena.open)return false;
            if(level() instanceof ServerLevel&&!arena.small&&arena.duel.move==Duel.Move.REST&&phase()!=2&&source.getEntity() instanceof Player){
                amount*=1.35f;
                ((ServerLevel)level()).sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,getX(),getY()+1.3,getZ(),15,.5,.5,.5,.15);
            }
            if(arena.small&&arena.shadow.exposed)amount*=1.35f;
            if(phase()==1||phase()==2){
                if(phase()==1&&source.getEntity() instanceof Player)arena.firstHit=true;
                float floor=getMaxHealth()*(phase()==1?2:1)/3f;
                amount=Math.min(amount,Math.max(0,getHealth()-floor));
            }
        }else if(amount>=getHealth()){
            if(level() instanceof ServerLevel w){
                if(owner!=null&&w.getPlayerByUUID(owner) instanceof ServerPlayer p)
                    Quest.chat(p,"The leprechaun vanished in smoke. Only in a dream can you kill him.");
                vanish();
            }
            return false;
        }
        return super.hurt(source,amount);
    }
    @Override protected void actuallyHurt(net.minecraft.world.damagesource.DamageSource source,float damage){
        if(arena==null&&leader==null)damage=Math.min(damage,Math.max(0,getHealth()-1));
        super.actuallyHurt(source,damage);
    }
    @Override public void die(net.minecraft.world.damagesource.DamageSource source){
        if(leader!=null&&!level().isClientSide)smoke();
        if(arena!=null&&!level().isClientSide)arena.victory();
        super.die(source);
    }
    @Override public void remove(RemovalReason reason){
        if(arena!=null)arena.close();
        super.remove(reason);
    }
}




