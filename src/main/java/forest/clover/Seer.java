package forest.clover;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class Seer extends PathfinderMob {
    static final EntityDataAccessor<String> ACTION=SynchedEntityData.defineId(Seer.class,EntityDataSerializers.STRING);
    int started;
    protected void defineSynchedData(){super.defineSynchedData();entityData.define(ACTION,"idle");}
    String action(){return entityData.get(ACTION);}
    void act(String clip){entityData.set(ACTION,clip);}
    public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(ACTION.equals(key))started=tickCount;
    }
    public Seer(EntityType<? extends Seer> type,Level world){
        super(type,world);
        setNoAi(true);setInvulnerable(true);setPersistenceRequired();
        setCustomName(Component.literal("Moira"));
        setCustomNameVisible(true);
    }
    public boolean isPushable(){return false;}
    protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(player instanceof ServerPlayer p){
            if(level().dimension()==Grove.KEY){Grove.travel(p);return InteractionResult.SUCCESS;}
            var d=Clover.data(p);
            if(Clover.progress(p)<0)Quest.chat(p,"Moira » "+(p.getPersistentData().getBoolean("CloverVictor")?"You're free.":"Bring me a four-leaf clover from a chest."));
            else switch(d.getInt("step")){
                case 0,1,2 -> {
                    d.putInt("step",1);
                    if(Rite.next(p)<0)Rite.start(p,this);
                    else Quest.chat(p,"§bMoira » §fI need his buckle, pipe and gold tooth. Throw the clover to find each cache. Open the barrels under blue lights with an empty hand.");
                }
                case 6 -> Quest.chat(p,"Moira » Follow me to the cauldron. Stay close.");
                case 3 -> Quest.chat(p,"Moira » The shadow awaits. Enter the stone circle behind the cottage.");
                default -> {
                    d.putInt("step",5);
                    Quest.chat(p,"§bMoira » §fThe shadow has fallen. Sleep at night in the Overworld. Kill its master in your dream. Dodge his leaps. Leave the circle to wake up.");
                }
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
