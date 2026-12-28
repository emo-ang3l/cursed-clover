package forest.clover;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.*;
import net.minecraftforge.common.loot.*;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;
import java.util.*;

@Mod("clover")
public class Clover {
    static final int LIMIT = 100;
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,"clover");
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS,"clover");
    static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"clover");
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,"clover");
    static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT =
        DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,"clover");
    static RegistryObject<Item> charm(String name){return ITEMS.register(name,()->new Item(new Item.Properties().rarity(Rarity.RARE)));}
    static final RegistryObject<Item> BALL=charm("ball"), BUCKLE=charm("buckle"), PIPE=charm("pipe"), TOOTH=charm("tooth");
    static final RegistryObject<Item> LEAF = ITEMS.register("clover",Quest.Leaf::new);
    static final RegistryObject<Block> BREW=BLOCKS.register("brew",()->new Block(Block.Properties.of().strength(-1,3600000).noOcclusion().lightLevel(s->10)));
    static final RegistryObject<Block> POT = BLOCKS.register("pot",Pot::new);
    static final RegistryObject<Block> ALTAR = BLOCKS.register("offering_pot",Offering::new);
    static final RegistryObject<Item> COIN = ITEMS.register("coin",()->new Item(new Item.Properties().rarity(Rarity.EPIC)));
    static final RegistryObject<Item> OFFERING = ITEMS.register("offering_pot",()->new BlockItem(ALTAR.get(),new Item.Properties()));
    static final RegistryObject<Item> POT_ITEM = ITEMS.register("pot",()->new BlockItem(POT.get(),new Item.Properties()));
    static final RegistryObject<EntityType<Keeper>> KEEPER = TYPES.register("keeper",()->
        EntityType.Builder.<Keeper>of(Keeper::new,MobCategory.MONSTER).sized(.65f,1.35f).clientTrackingRange(10).build("clover:keeper"));
    static final RegistryObject<EntityType<Relic>> RELIC = TYPES.register("relic",()->
        EntityType.Builder.<Relic>of(Relic::new,MobCategory.MISC).sized(.32f,.32f).clientTrackingRange(6).updateInterval(1).build("clover:relic"));
    static final RegistryObject<EntityType<Seer>> SEER = TYPES.register("seer",()->
        EntityType.Builder.<Seer>of(Seer::new,MobCategory.MISC).sized(.7f,1.58f).clientTrackingRange(8).build("clover:seer"));
    static final RegistryObject<Codec<Luck>> LUCK = LOOT.register("luck",Luck::makeCodec);

    static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(id("state"),()->"2","2"::equals,"2"::equals);
    static final Map<String,RegistryObject<SoundEvent>> AUDIO = new HashMap<>();
    static ResourceLocation id(String key){return new ResourceLocation("clover",key);}
    record Status(int gold,boolean scare,boolean warning){}
    static int displayed = -1;
    static long scareUntil,warningUntil,darkUntil;
    record Eclipse(int milliseconds){}
    static void darken(ServerPlayer p){
        NET.send(PacketDistributor.PLAYER.with(()->p),new Eclipse(3000));
    }

    public Clover(){
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        for(String key:List.of("laugh","patter","stomp","scream","chase","warning","whistle","breath","coins","ending","found","more","count","notice","pockets","hundred","paid","circle","hands","seer","oath","wager","wrath"))
            AUDIO.put(key,SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(id(key))));
        for(var registry:List.of(ITEMS,BLOCKS,TYPES,SOUNDS,LOOT))registry.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creative);
        MinecraftForge.EVENT_BUS.register(this);
        NET.messageBuilder(Status.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((s,b)->b.writeInt(s.gold()).writeBoolean(s.scare()).writeBoolean(s.warning()))
            .decoder(b->new Status(b.readInt(),b.readBoolean(),b.readBoolean()))
            .consumerMainThread((s,ctx)->{
                displayed=s.gold();
                if(s.warning())warningUntil=System.currentTimeMillis()+10000;
                if(s.gold()<0)warningUntil=0;
                if(s.scare())scareUntil=System.currentTimeMillis()+650;
                ctx.get().setPacketHandled(true);
            }).add();
        NET.messageBuilder(Eclipse.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((s,b)->b.writeInt(s.milliseconds()))
            .decoder(b->new Eclipse(b.readInt()))
            .consumerMainThread((s,ctx)->{
                darkUntil=net.minecraft.Util.getMillis()+s.milliseconds();
                ctx.get().setPacketHandled(true);
            }).add();
    }
    void attributes(EntityAttributeCreationEvent event){event.put(KEEPER.get(),Keeper.attributes().build());event.put(SEER.get(),Mob.createMobAttributes().build());}
    void creative(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES){e.accept(LEAF.get());e.accept(POT_ITEM.get());e.accept(OFFERING.get());e.accept(COIN.get());}
    }
    static void send(ServerPlayer p,boolean scare){
        NET.send(PacketDistributor.PLAYER.with(()->p),new Status(progress(p),scare,false));
    }
    static CompoundTag data(Player p){
        var root=p.getPersistentData();
        if(!root.contains("CursedClover"))root.put("CursedClover",new CompoundTag());
        return root.getCompound("CursedClover");
    }
    static int progress(Player p){return data(p).getBoolean("active")?data(p).getInt("gold"):-1;}
    static void message(Player p,String text){p.displayClientMessage(Component.literal(text),true);}
    static void finish(ServerPlayer p){
        Director.stop(p);
        p.getPersistentData().remove("CursedClover");
        send(p,false);
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p)send(p,false);
    }
    @SubscribeEvent public void clone(PlayerEvent.Clone e){
        var old=e.getOriginal().getPersistentData();
        var copy=e.getEntity().getPersistentData();
        for(String key:List.of("CursedClover","CloverVictor","CloverHome","CloverGuide")){
            if(old.contains(key))copy.put(key,old.get(key).copy());
        }
    }
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p)send(p,false);
    }
    static class Luck extends LootModifier {
        static Codec<Luck> makeCodec(){return com.mojang.serialization.codecs.RecordCodecBuilder.create(instance->codecStart(instance).apply(instance,Luck::new));}
        Luck(LootItemCondition[] conditions){super(conditions);}
        public Codec<? extends IGlobalLootModifier> codec(){return LUCK.get();}
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> items,LootContext ctx){
            var table=ctx.getQueriedLootTableId();
            if(table==null||!table.getPath().startsWith("chests/"))return items;
            var rng=ctx.getRandom();
            if(ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Player p && progress(p)>=0){
                if(rng.nextFloat()<.75f)items.add(new ItemStack(Items.GOLD_INGOT,2+rng.nextInt(5)));
            }
            if(rng.nextFloat()<.14f)items.add(new ItemStack(LEAF.get()));
            return items;
        }
    }
    static class Offering extends Pot {
        public InteractionResult use(BlockState state,Level world,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit){
            if(user instanceof ServerPlayer p){
                int debt=progress(p);
                if(debt<0){message(p,"The cauldron is empty. You owe nothing.");}
                else {
                    if(debt>=LIMIT){Quest.chat(p,"The cauldron has gone black. Find Moira and enter the dream.");return InteractionResult.SUCCESS;}
                    int paid=p.getInventory().clearOrCountMatchingItems(s->s.is(Items.GOLD_INGOT),Math.max(1,debt),p.inventoryMenu.getCraftSlots());
                    var d=data(p);
                    d.putInt("last",p.getInventory().countItem(Items.GOLD_INGOT));
                    if(debt<=paid){
                        d.putInt("gold",0);Director.retire(p);send(p,false);
                        message(p,"Your debt is paid, but the curse remains. Find Moira.");
                    }else if(paid>0){
                        d.putInt("gold",debt-paid);
                        Director.retire(p);
                        send(p,false);
                        message(p,"Still owed: "+progress(p));
                    }else message(p,"Return gold to the cauldron. Debt: "+debt);
                    if(paid>0)Director.cue(p,"coins");
                }
            }
            return InteractionResult.sidedSuccess(world.isClientSide);
        }
    }
    static class Pot extends Block {
        Pot(){super(Properties.of().strength(1.5f).sound(SoundType.METAL).noOcclusion());}
        public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){
            return box(1,0,1,15,12,15);
        }
        public InteractionResult use(BlockState state,Level world,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(!world.isClientSide && world.getBlockState(pos).is(this)){
                world.removeBlock(pos,false);
                int count=3+world.random.nextInt(5)+(progress(p)>=0?3:0);
                popResource(world,pos,new ItemStack(Items.GOLD_INGOT,count));
                world.playSound(null,pos,SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.BLOCKS,1,.65f);
            }
            return InteractionResult.sidedSuccess(world.isClientSide);
        }
    }
    static class Forest extends SavedData {
        final Set<Long> visited=new HashSet<>();
        static Forest load(CompoundTag tag){
            Forest forest=new Forest();
            for(long pos:tag.getLongArray("pots"))forest.visited.add(pos);
            return forest;
        }
        public CompoundTag save(CompoundTag tag){
            tag.putLongArray("pots",visited.stream().mapToLong(Long::longValue).toArray());return tag;
        }
        static void populate(ServerPlayer p){
            var world=p.serverLevel();
            if(world.dimension()!=Level.OVERWORLD)return;
            var record=world.getDataStorage().computeIfAbsent(Forest::load,Forest::new,"clover_forest");
            var center=p.chunkPosition();
            for(int x=center.x-3;x<=center.x+3;x++)for(int z=center.z-3;z<=center.z+3;z++){
                long key=ChunkPos.asLong(x,z);
                if(record.visited.contains(key)||!world.hasChunk(x,z))continue;
                Random rng=new Random(world.getSeed() ^ (key*0x9E3779B97F4A7C15L));
                if(rng.nextInt(6)!=0)continue;
                record.visited.add(key);record.setDirty();
                for(int trial=0;trial<6;trial++){
                    var pos=world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        new BlockPos(x*16+rng.nextInt(16),0,z*16+rng.nextInt(16)));
                    if(world.getBiome(pos).is(BiomeTags.IS_FOREST)&&world.isEmptyBlock(pos)
                        &&world.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)){
                        world.setBlock(pos,(rng.nextInt(5)==0?ALTAR:POT).get().defaultBlockState(),3);break;
                    }
                }
            }
        }
    }
    static boolean steal(Container c){
        for(int i=0;i<c.getContainerSize();i++)if(c.getItem(i).is(Items.GOLD_INGOT)){
            c.removeItem(i,1);c.setChanged();return true;
        }
        return false;
    }
    static void theft(ServerPlayer p){
        boolean stolen=false;
        var level=p.serverLevel();
        var center=p.chunkPosition();
        for(int x=center.x-1;x<=center.x+1&&!stolen;x++)for(int z=center.z-1;z<=center.z+1&&!stolen;z++){
            if(!level.hasChunk(x,z))continue;
            for(var be:level.getChunk(x,z).getBlockEntities().values()){
                if(be instanceof ChestBlockEntity chest && chest.getBlockPos().closerThan(p.blockPosition(),12)
                    &&!chest.saveWithoutMetadata().contains("LootTable") && steal(chest)){stolen=true;break;}
            }
        }
        if(stolen||steal(p.getInventory())){
            Director.stolen(p);
            message(p,stolen?"An ingot is missing from your chest…":"Your pockets feel lighter…");
            p.playNotifySound(AUDIO.get("laugh").get(),SoundSource.HOSTILE,.85f,.85f);
        }
    }
    @SubscribeEvent public void shortcuts(net.minecraftforge.event.RegisterCommandsEvent e){
        var root=net.minecraft.commands.Commands.literal("clover").requires(s->s.hasPermission(2));
        for(String name:List.of("house","ritual","dream","phase2","phase3"))
            root.then(net.minecraft.commands.Commands.literal(name).executes(ctx->Rite.skip(ctx.getSource().getPlayerOrException(),name)));
        e.getDispatcher().register(root);
    }
    @SubscribeEvent public void collect(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&Rite.collect(p,e.getPos())){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        }
    }
    @SubscribeEvent public void nightmare(net.minecraftforge.event.entity.living.LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&p.level().dimension()==Grove.KEY&&data(p).getInt("step")==5){
            event.setCanceled(true);
            p.setHealth(4);p.clearFire();p.invulnerableTime=60;
            data(p).putBoolean("wake",true);
            Quest.chat(p,"The nightmare ends, but the curse remains. Sleep again to face him.");
        }
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator())return;
        if(p.tickCount%60==5)Forest.populate(p);
        if(p.tickCount%5!=0){
            if(p.level().dimension()==Level.OVERWORLD&&data(p).getInt("step")==6){
                var h=Wood.get(p.serverLevel()).home;
                if(h!=null)Rite.tick(p,h);
            }
            return;
        }
        var d=data(p);
        var inv=p.getInventory();
        int gold=inv.countItem(Items.GOLD_INGOT);
        if(p.level().dimension()==Grove.KEY){
            if(d.getBoolean("wake")){d.remove("wake");Grove.travel(p);return;}
            Grove.tick(p);
            if(progress(p)>=0&&gold>d.getInt("last"))Director.increase(p,gold-d.getInt("last"));
            d.putInt("last",gold);
            return;
        }
        if(p.level().dimension()==Level.OVERWORLD&&progress(p)>=0&&d.getInt("step")!=5)Director.sleep(p);
        if(p.level().dimension()==Level.OVERWORLD&&Wood.tick(p))return;
        if(progress(p)<0){
            if(!inv.contains(new ItemStack(LEAF.get()))||p.getPersistentData().getBoolean("CloverVictor"))return;
            d.putBoolean("active",true);d.putInt("gold",0);d.putInt("last",gold);Director.schedule(p);
            Quest.note(p);
            Quest.say(p,"found","Oh! You found my lucky clover!",1.0f);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,1);
            send(p,false);
        }
        if(!d.getBoolean("note"))Quest.note(p);
        if(progress(p)>=36&&p.isSleeping()&&!d.getBoolean("slept")&&p.getRandom().nextFloat()<.65f)theft(p);
        d.putBoolean("slept",p.isSleeping());
        int diff=gold-d.getInt("last");
        d.putInt("last",inv.countItem(Items.GOLD_INGOT));
        if(diff>0)Director.increase(p,diff);
        Director.tick(p);
    }
}
