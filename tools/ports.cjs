const fs=require('fs')
const versions=require('./forge-targets.json')
if(process.argv[2] && !Object.hasOwn(versions,process.argv[2])) throw Error('Unsupported target')
for(let [v,[forge,pack]] of Object.entries(versions)){
if(process.argv[2]&&v!==process.argv[2])continue
let dir='build/ports/'+v+'/'
fs.mkdirSync(dir,{recursive:true})
fs.cpSync('src',dir+'src',{recursive:true})
for(let f of ['settings.gradle','gradle.properties','build.gradle','src/main/resources/pack.mcmeta','src/main/resources/META-INF/mods.toml']){
let a=fs.readFileSync(f,'utf8').replaceAll('1.20.1',v).replace('47.4.20',forge).replace('[47,)', '['+forge.split('.')[0]+',)').replace('"pack_format":15','"pack_format":'+pack)
fs.writeFileSync(dir+f,a)}
// Forge 48+ changed channels and the SavedData factory. Older versions use PoseStack for HUD drawing.
const major=parseInt(forge)
const j=dir+'src/main/java/forest/clover/'
function edit(file,fn){let a=fs.readFileSync(file,'utf8');fs.writeFileSync(file,fn(a))}
for(let file of fs.readdirSync(j))edit(j+file,a=>{
if(major>=48){
a=a.replace('import net.minecraftforge.network.simple.SimpleChannel;','')
.replace(/NetworkRegistry.newSimpleChannel\(.*?;/,'ChannelBuilder.named(id("state")).networkProtocolVersion(2).simpleChannel();')
.replaceAll('ctx.get().setPacketHandled','ctx.setPacketHandled')
.replace(/NET.send\(PacketDistributor.PLAYER.with\(\(\)->p\),(.*)\);/g,'NET.send($1,PacketDistributor.PLAYER.with(p));')
.replace(/computeIfAbsent\((\w+)::load,\1::new,/g,'computeIfAbsent(new net.minecraft.world.level.saveddata.SavedData.Factory<>($1::new,$1::load,null),')
}
if(major<=45){
a=a.replaceAll('serverLevel()','getLevel()').replace(/\blevel\(\)/g,'level')
.replaceAll('Block.Properties.of()','Block.Properties.of(net.minecraft.world.level.material.Material.METAL)')
if(major<=44)a=a.replace(/(\w+\.)?damageSources\(\).mobAttack/g,'net.minecraft.world.damagesource.DamageSource.mobAttack')
a=a.replaceAll('var g=event.getGuiGraphics();','var g=event.getPoseStack();')
.replaceAll('g.guiWidth()','event.getWindow().getGuiScaledWidth()').replaceAll('g.guiHeight()','event.getWindow().getGuiScaledHeight()')
.replaceAll('g.pose();','g;').replaceAll('g.fill(','net.minecraft.client.gui.GuiComponent.fill(g,')
.replace('g.drawCenteredString(','net.minecraft.client.gui.GuiComponent.drawCenteredString(g,')
.replace('g.drawString(','net.minecraft.client.gui.GuiComponent.drawString(g,')
.replace('g.blit(GOLD,','com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0,GOLD);net.minecraft.client.gui.GuiComponent.blit(g,')
.replace(/g.fillGradient\((.*)\);/g,'new Gradient().draw(g,$1);')
.replace('public static class Hud {', 'public static class Hud { static class Gradient extends net.minecraft.client.gui.GuiComponent {void draw(PoseStack stack,int x,int y,int r,int b,int c,int d){fillGradient(stack,x,y,r,b,c,d);}}')
}
if(major<=45){
a=a.replace('BuildCreativeModeTabContentsEvent','CreativeModeTabEvent.BuildContents').replace('e.getTabKey()','e.getTab()')
if(major<=44)a=a.replace('w.getChunkSource().chunkMap.resendBiomesForChunks(List.of(ch));','for(var watcher:w.getChunkSource().chunkMap.getPlayers(ch.getPos(),false)) watcher.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(ch,w.getLightEngine(),null,null,true));')
}
if(major<=43){
a=a.replace('import com.mojang.math.Axis;','import com.mojang.math.Vector3f;').replaceAll('mulPose(Axis.','mulPose(Vector3f.')
.replace('import net.minecraft.core.registries.Registries;','import net.minecraft.core.Registry;').replace(/\bRegistries\.(BIOME|DIMENSION)\b/g,'Registry.$1_REGISTRY')
.replaceAll('SoundEvent.createVariableRangeEvent(','new SoundEvent(')
.replace('bus.addListener(this::creative);','').replace(/    void creative\([^]+?\n    }/,'')
.replaceAll('new Item.Properties()','new Item.Properties().tab(CreativeModeTab.TAB_MISC)')
.replaceAll('new Properties().stacksTo','new Properties().tab(CreativeModeTab.TAB_MISC).stacksTo')
}
if(major<=45)a=a.replace('super(Properties.of()','super(Properties.of(net.minecraft.world.level.material.Material.METAL)')
if(major<=44)a=a.replaceAll('source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)','source.isFall()').replace('damageSources().thrown','net.minecraft.world.damagesource.DamageSource.thrown')
if(major<=43)a=a.replace('super(new Properties().rarity','super(new Properties().tab(CreativeModeTab.TAB_MISC).rarity')
// Forge 40 uses loot serializers instead of codecs.
if(major===40){
a=a.replace(/(?:net\.minecraft\.network\.chat\.)?Component.literal\(/g,'new net.minecraft.network.chat.TextComponent(')
.replace('p.sendSystemMessage(new net.minecraft.network.chat.TextComponent("§2☘ §7"+text));','p.sendMessage(new net.minecraft.network.chat.TextComponent("§2☘ §7"+text),net.minecraft.Util.NIL_UUID);')
.replace('ForgeRegistries.ENTITY_TYPES','ForgeRegistries.ENTITIES')
.replace(/\be.getEntity\(\)/g,'e.getPlayer()')
.replaceAll('consumerMainThread((s,ctx)->{','consumer((s,ctx)->{ctx.get().enqueueWork(()->{').replaceAll('ctx.get().setPacketHandled','});ctx.get().setPacketHandled')
.replace('Codec<? extends IGlobalLootModifier>','GlobalLootModifierSerializer<?>')
.replace('Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS','Keys.LOOT_MODIFIER_SERIALIZERS')
.replace(/static final RegistryObject<Codec<Luck>> LUCK.*/, 'static final RegistryObject<GlobalLootModifierSerializer<Luck>> LUCK = LOOT.register("luck", Luck.Serializer::new);')
.replace(/static Codec<Luck> makeCodec.*/, `static class Serializer extends GlobalLootModifierSerializer<Luck>{
            public Luck read(ResourceLocation id,com.google.gson.JsonObject json,LootItemCondition[] conditions){return new Luck(conditions);}
            public com.google.gson.JsonObject write(Luck luck){return makeConditions(luck.conditions);}
        }`)
.replace(/public Codec<\? extends IGlobalLootModifier> codec.*/,'')
.replaceAll('ObjectArrayList<ItemStack>','List<ItemStack>')
.replace('import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;','')
.replace('CustomizeGuiOverlayEvent.BossEventProgress','RenderGameOverlayEvent.BossInfo')
.replace('RenderGuiEvent.Pre event){','RenderGameOverlayEvent.Pre event){if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL)return;')
.replace('RenderGuiOverlayEvent.Post','RenderGameOverlayEvent.Post')
.replace('!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())','event.getType()!=RenderGameOverlayEvent.ElementType.ALL')
.replaceAll('event.getPoseStack()','event.getMatrixStack()')
.replace('ClientPlayerNetworkEvent.LoggingOut','ClientPlayerNetworkEvent.LoggedOutEvent')
}
if(major<=45)a=a.replaceAll('onGround()', 'isOnGround()')
if(major<=44)a=a.replaceAll('BlockPos.containing(', 'new BlockPos(').replace('setMaxUpStep(1);','maxUpStep=1;').replace('e.getOwner()==p','p.getUUID().equals(e.getThrower())').replace('s.isSolid()','s.getMaterial().isSolid()')
if(major<=43)a=a.replaceAll('org.joml.Vector3f','com.mojang.math.Vector3f')
if(major===40)a=a.replace('w.getChunkSource().randomState().sampler()','w.getChunkSource().getGenerator().climateSampler()')
if(major===40)a=a.replace(',src.randomState()','')
if(major===45)a=a.replace('s.isSolid()','s.getMaterial().isSolid()')
return a})
if(major<=44)edit(dir+'src/main/resources/data/clover/worldgen/biome/hollow.json',a=>a.replace('"has_precipitation":true','"precipitation":"rain","category":"forest"'))

}
