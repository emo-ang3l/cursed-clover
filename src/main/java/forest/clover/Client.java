package forest.clover;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.*;
import java.util.Map;

@Mod.EventBusSubscriber(modid="clover",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public class Client {
    static Rig jester,calm,feral,crawler,seer;
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        crawler=read("crawler");seer=read("seer");
        e.registerEntityRenderer(Clover.SEER.get(),SeerRenderer::new);
        e.registerEntityRenderer(Clover.RELIC.get(),BallRenderer::new);
        jester=read("jester");calm=read("calm");feral=read("feral");
        e.registerEntityRenderer(Clover.KEEPER.get(),Renderer::new);
    }
    static Rig read(String name){
        try(var stream=Client.class.getResourceAsStream("/assets/clover/rig/"+name+".json");
            var reader=new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)){
            return new Gson().fromJson(reader,Rig.class);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static class BallRenderer extends ThrownItemRenderer<Relic> {
        BallRenderer(EntityRendererProvider.Context ctx){super(ctx);}
        @Override public void render(Relic relic,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
            if(!relic.getItem().is(Clover.BALL.get())){
                super.render(relic,yaw,partial,pose,buffers,light);return;
            }
            pose.pushPose();
            pose.scale(.094f,.094f,.094f);
            float flight=Math.min(1f,(relic.tickCount+partial)/16f);
            float spin=360f*(2*flight-flight*flight);
            pose.mulPose(Axis.XP.rotationDegrees(spin));
            pose.mulPose(Axis.YP.rotationDegrees(spin*.55f));
            var out=buffers.getBuffer(RenderType.entityCutoutNoCull(Clover.id("textures/entity/feral.png")));
            var children=jester.root.children;
            for(var cube:children[children.length-1].cubes)cube.draw(pose,out,light);
            pose.popPose();
        }
    }
    static class SeerRenderer extends EntityRenderer<Seer>{
        SeerRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.42f;}
        public ResourceLocation getTextureLocation(Seer woman){return Clover.id("textures/entity/feral.png");}
        public void render(Seer woman,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180-yaw));
            pose.scale(.066f,.066f,.066f);
            String clip=woman.action();
            float t=(woman.tickCount-woman.started+partial)/20f;
            float len=seer.lengths.get(clip);
            seer.root.draw(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(woman))),clip,
                clip.equals("cast")?Math.min(t,len):t%len,light);
            pose.popPose();
            super.render(woman,yaw,partial,pose,buffers,light);
        }
    }
    static class Renderer extends EntityRenderer<Keeper>{
        Renderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.5f;}
        public ResourceLocation getTextureLocation(Keeper mob){
            return Clover.id("textures/entity/"+(mob.big()?"feral":"calm")+".png");
        }
        public void render(Keeper mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
            if(mob.isInvisible())return;
            if(!mob.big()&&mob.isCurrentlyGlowing())light=LightTexture.FULL_BRIGHT;
            var rig=mob.phase()==3?crawler:mob.phase()==2&&(mob.action().startsWith("juggle")||mob.action().startsWith("scoop"))?jester:mob.big()?feral:calm;
            String clip=mob.action();
            float time=Math.max(0,(mob.tickCount-mob.actionStart+partial)/20f);
            boolean reveal=clip.equals("reveal");
            float stretch=Mth.clamp((time-.5f)/1.32f,0f,1f);
            if(reveal){
                rig=stretch<.35f?calm:feral;
                clip="idle";
            }
            if(clip.equals("juggle1"))time+=.45f;
            float length=rig.lengths.getOrDefault(clip,1f);
            time=switch(clip){
                case "cleave","leap","land","rush","volley","scoop0","scoop1","scoop2","punch","grab","spotted_flee","grow_arms" -> Math.min(time,length);
                default -> time%length;
            };
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180-yaw));
            float size=mob.phase()>0?.094f:.0625f;
            pose.scale(size,size,size);
            if(reveal){
                float scale=stretch<.35f?1f:.63f+.37f*stretch;
                pose.scale(scale,stretch<.35f?1f+stretch*.65f:scale,scale);
                pose.mulPose(Axis.ZP.rotationDegrees((float)Math.sin(time*38)*4*(1-stretch)));
            }
            String form=rig==calm?"calm":rig==crawler?"crawler":"feral";
            ResourceLocation texture=Clover.id("textures/entity/"+form+".png");
            rig.root.draw(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),clip,time,light);
            pose.popPose();
            super.render(mob,yaw,partial,pose,buffers,light);
        }
    }
    static class Rig {Bone root;Map<String,Float> lengths;}
    static void rotate(PoseStack pose,float[] angles){
        pose.mulPose(Axis.ZP.rotationDegrees(angles[2]));
        pose.mulPose(Axis.YP.rotationDegrees(angles[1]));
        pose.mulPose(Axis.XP.rotationDegrees(angles[0]));
    }
    static class Bone {
        float[] pivot;
        Bone[] children;
        Cube[] cubes;
        Map<String,Map<String,float[][]>> clips;
        static float[] sample(float[][] frames,float t){
            int i=0;
            while(i+1<frames.length&&frames[i+1][0]<=t)i++;
            float[] a=frames[i],b=frames[Math.min(i+1,frames.length-1)];
            float f=a==b?0:Mth.clamp((t-a[0])/(b[0]-a[0]),0,1);
            return new float[]{Mth.lerp(f,a[1],b[1]),Mth.lerp(f,a[2],b[2]),Mth.lerp(f,a[3],b[3])};
        }
        void draw(PoseStack pose,VertexConsumer out,String clip,float time,int light){
            pose.pushPose();
            var tracks=clips.get(clip);
            if(tracks!=null){
                if(tracks.containsKey("position")){
                    var offset=sample(tracks.get("position"),time);
                    pose.translate(offset[0],offset[1],offset[2]);
                }
                pose.translate(pivot[0],pivot[1],pivot[2]);
                if(tracks.containsKey("rotation"))rotate(pose,sample(tracks.get("rotation"),time));
                if(tracks.containsKey("scale")){
                    var scale=sample(tracks.get("scale"),time);
                    pose.scale(scale[0],scale[1],scale[2]);
                }
                pose.translate(-pivot[0],-pivot[1],-pivot[2]);
            }
            for(Cube cube:cubes)cube.draw(pose,out,light);
            for(Bone child:children)child.draw(pose,out,clip,time,light);
            pose.popPose();
        }
    }
    static class Cube {
        float[] from,to,pivot,rot;
        float[][] uv;
        static final int[][] FACES={{2,3,1,0},{7,6,4,5},{6,2,0,4},{3,7,5,1},{6,7,3,2},{0,1,5,4}};
        static final int[][] NORMAL={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}};
        void draw(PoseStack stack,VertexConsumer out,int light){
            stack.pushPose();
            stack.translate(pivot[0],pivot[1],pivot[2]);rotate(stack,rot);
            stack.translate(-pivot[0],-pivot[1],-pivot[2]);
            var p=stack.last();
            for(int f=0;f<6;f++){
                int[] n=NORMAL[f];float[] tex=uv[f];
                int brightness=tex[0]>=64&&tex[0]<96&&tex[1]==16?LightTexture.FULL_BRIGHT:light;
                for(int j=0;j<4;j++){
                    int k=FACES[f][j];
                    out.vertex(p.pose(),(k&1)==0?from[0]:to[0],(k&2)==0?from[1]:to[1],(k&4)==0?from[2]:to[2])
                        .color(255,255,255,255).uv(tex[j==0||j==3?0:2]/128,tex[j<2?1:3]/128)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(brightness).normal(p.normal(),n[0],n[1],n[2]).endVertex();
                }
            }
            stack.popPose();
        }
    }
    @Mod.EventBusSubscriber(modid="clover",value=Dist.CLIENT)
    public static class Hud {
        static java.util.UUID lastBar;
        static float trailing,previous;
        static long updated,hold;
        @SubscribeEvent public static void keeperBar(CustomizeGuiOverlayEvent.BossEventProgress event){
            var b=event.getBossEvent();
            String title=b.getName().getString();
            boolean shadow=title.startsWith("Shadow • ");
            if(!shadow&&!title.startsWith("The Red Keeper • "))return;
            event.setCanceled(true);event.setIncrement(30);
            var mc=Minecraft.getInstance();
            var g=event.getGuiGraphics();
            int width=Math.min(328,g.guiWidth()*3/5);
            int x=(g.guiWidth()-width)/2,y=event.getY()+4;
            long time=net.minecraft.Util.getMillis();
            float hp=b.getProgress();
            if(!b.getId().equals(lastBar)||time-updated>1500){
                lastBar=b.getId();trailing=previous=hp;hold=0;
            }
            if(hp<previous)hold=time+320;
            if(time>hold)trailing=Math.max(hp,trailing-(time-updated)*.00034f);
            previous=hp;updated=time;
            boolean green=b.getColor()==net.minecraft.world.BossEvent.BossBarColor.GREEN;
            boolean broken=b.getColor()==net.minecraft.world.BossEvent.BossBarColor.RED;
            int trim=broken?0xffffe4a0:shadow?0xff68ead0:0xffae8950;
            if(shadow){
                int glow=40+(int)(25*Math.sin(time*.008));
                g.fill(x-5,y-4,x+width+5,y+10,(glow<<24)|(broken?0xffbd53:0x38ffbd));
            }
            g.drawCenteredString(mc.font,title,g.guiWidth()/2,y-11,0xfff5dfb3);
            g.fill(x-3,y-2,x+width+3,y+8,0xd9130e0a);
            g.fill(x-1,y-1,x+width+1,y+7,trim);
            g.fill(x,y,x+width,y+6,0xff241815);
            int end=x+Math.round(width*hp);
            g.fill(x,y+1,x+Math.round(width*trailing),y+5,0xffecb859);
            g.fill(x,y+1,end,y+5,green?0xff337446:broken?0xffdc4827:0xff902022);
            g.fill(x,y+1,end,y+2,green?0xff9ede77:0xffef8962);
            if(!shadow)for(int i=1;i<=2;i++)g.fill(x+width*i/3,y-1,x+width*i/3+1,y+7,trim);
            for(int dx:new int[]{x-5,x+width+4})for(int j=-3;j<=3;j++)
                g.fill(dx+j,y+Math.abs(j),dx+j+1,y+7-Math.abs(j),trim);
        }
        static final ResourceLocation GOLD=Clover.id("textures/gui/coin.png");
        @SubscribeEvent public static void eclipse(net.minecraftforge.client.event.RenderGuiEvent.Pre event){
            long left=Clover.darkUntil-net.minecraft.Util.getMillis();
            var mc=Minecraft.getInstance();
            if(left<=0||mc.player==null||!mc.player.isAlive())return;
            var g=event.getGuiGraphics();
            float t=Mth.clamp(Math.min((3000-left)/180f,left/650f),0,1);
            int w=g.guiWidth(),h=g.guiHeight();
            int shade=(Math.round(165*t)<<24)|0x020407;
            int edge=(Math.round(170*t)<<24)|0x020407;
            g.fill(0,0,w,h,shade);
            g.fillGradient(0,0,w,h/2,edge,0);
            g.fillGradient(0,h/2,w,h,0,edge);
        }
        @SubscribeEvent public static void render(RenderGuiOverlayEvent.Post event){
            if(!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id()))return;
            var mc=Minecraft.getInstance();
            if(mc.player==null||mc.options.hideGui)return;
            var g=event.getGuiGraphics();
            int w=g.guiWidth(),h=g.guiHeight();
            if(Clover.displayed>=0&&mc.level.dimension()!=Grove.KEY){
                int y=h/2-9;
                if(Clover.warningUntil>System.currentTimeMillis()){
                    y+=mc.level.random.nextInt(5)-2;
                    w-=mc.level.random.nextInt(4);
                }
                g.fill(w-72,y-2,w-4,y+19,0xc01a100b);
                g.blit(GOLD,w-69,y,0,0,16,16,16,16);
                g.drawString(mc.font,Clover.displayed+" / "+Clover.LIMIT,w-49,y+4,Clover.displayed>=76?0xff5945:0xffdc61);
                g.fill(w-70,y+17,w-70+64*Clover.displayed/Clover.LIMIT,y+19,0xffdb9227);
            }
            long remaining=Clover.scareUntil-System.currentTimeMillis();
            if(remaining>0&&feral!=null){
                g.fill(0,0,w,h,0xee170302);
                var pose=g.pose();pose.pushPose();
                float scale=h*(.063f+.032f*(1-remaining/650f));
                pose.translate(w*.5f+3*Math.sin(remaining),h*.5f,100);
                pose.scale(scale,-scale,scale*.18f);
                pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.translate(0,-26,0);
                var buffers=mc.renderBuffers().bufferSource();
                feral.root.draw(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(Clover.id("textures/entity/feral.png"))),"idle",.3f,LightTexture.FULL_BRIGHT);
                buffers.endBatch();pose.popPose();
            }
        }
        @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
            Clover.darkUntil=0;Clover.displayed=-1;Clover.scareUntil=0;Clover.warningUntil=0;
        }
    }
}

