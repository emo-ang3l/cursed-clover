package forest.clover;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.level.block.Blocks.*;
import java.util.*;

final class Wood extends SavedData {
    BlockPos home;
    int built;
    static final int[][] stones={{-19,10},{19,-19},{-14,-53}};
    public CompoundTag save(CompoundTag t){
        if(home!=null)t.putLong("home",home.asLong());
        t.putInt("built",built);return t;
    }
    static Wood load(CompoundTag t){
        Wood v=new Wood();
        if(t.contains("home"))v.home=BlockPos.of(t.getLong("home"));
        v.built=t.getInt("built");return v;
    }
    static Wood get(ServerLevel w){return w.getDataStorage().computeIfAbsent(Wood::load,Wood::new,"clover_cottage_v3");}
    static BlockPos find(ServerPlayer p){
        var w=p.serverLevel();var v=get(w);
        if(v.home!=null)return v.home;
        var path=w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("region");
        var src=w.getChunkSource();
        double best=Double.MAX_VALUE;
        for(int r=0;r<=10&&best>1200;r++)
        for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++){
            if(Math.max(Math.abs(a),Math.abs(b))!=r)continue;
            int rx=(p.getBlockX()>>9)+a,rz=(p.getBlockZ()>>9)+b;
            if(java.nio.file.Files.exists(path.resolve("r."+rx+"."+rz+".mca")))continue;
            int x=512*rx+256,z=512*rz+256;
            if(!w.getWorldBorder().isWithinBounds(new BlockPos(x,64,z))||w.hasChunk(x>>4,z>>4))continue;
            int min=500,max=-500;
            for(int dx:new int[]{-14,14})for(int dz:new int[]{-42,6}){
                int y=src.getGenerator().getBaseHeight(x+dx,z+dz,Heightmap.Types.OCEAN_FLOOR_WG,w,src.randomState());
                min=Math.min(min,y);max=Math.max(max,y);
            }
            double score=Math.hypot(p.getX()-x,p.getZ()-z)+25*(max-min)+80*Math.max(0,w.getSeaLevel()-min);
            if(max-min<=8&&min>=w.getSeaLevel()-1&&score<best){
                best=score;v.home=new BlockPos(x,Math.max(w.getSeaLevel()+1,(min+max)/2),z);v.setDirty();
            }
            if(best<Double.MAX_VALUE&&r>2)return v.home;
        }
        if(v.home==null)Quest.chat(p,"No suitable ground nearby. Try the edge of the explored world.");
        return v.home;
    }
    static boolean tick(ServerPlayer p){
        var w=p.serverLevel();var v=get(w);var h=v.home;
        var d=Clover.data(p);int step=d.getInt("step");
        if(step==5&&p.isSleeping()&&Clover.progress(p)>=0){
            if(w.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL||p.isCreative()){
                Clover.message(p,"Use Survival mode on a difficulty other than Peaceful.");return true;
            }
            p.stopSleepInBed(true,true);Grove.travel(p);return true;
        }
        if(h==null||!p.blockPosition().closerThan(h,185))return false;
        if(v.built<24){v.generate(w);return false;}
        if(!h.closerThan(p.blockPosition(),72)||Clover.progress(p)<0)return false;
        int now=p.getInventory().countItem(net.minecraft.world.item.Items.GOLD_INGOT);
        if(now>d.getInt("last"))Director.increase(p,now-d.getInt("last"));
        d.putInt("last",now);
        if(step==6)Rite.tick(p,h);
        var c=h.north(33);
        if(step==3&&(c.closerThan(p.blockPosition(),12)||d.getBoolean("summon")&&c.closerThan(p.blockPosition(),17))&&!p.isCreative()&&w.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL
            &&w.getEntitiesOfClass(Keeper.class,new AABB(c).inflate(20),k->k.arena!=null&&k.isAlive()).isEmpty()){
            var k=Clover.KEEPER.get().create(w);k.moveTo(c,.0f,0);k.owner=p.getUUID();
            d.remove("summon");k.arena=new Arena(k,c,true);w.addFreshEntity(k);
        }
        return true;
    }
    int ground(ServerLevel w,int x,int z){
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        while(y>w.getMinBuildHeight()+1){
            var s=w.getBlockState(new BlockPos(x,y-1,z));
            if(!s.is(net.minecraft.tags.BlockTags.LOGS)&&!s.is(net.minecraft.tags.BlockTags.LEAVES)&&(s.isSolid()||!s.getFluidState().isEmpty()))break;
            y--;
        }
        return y;
    }
    void generate(ServerLevel w){
        if(built==0){
            w.getChunkAt(home);
            home=new BlockPos(home.getX(),ground(w,home.getX(),home.getZ()),home.getZ());
        }
        int x=(home.getX()>>4)-2+built%4,z=(home.getZ()>>4)-4+built/4;
        var ch=w.getChunk(x,z);
        var biome=w.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.BIOME,Clover.id("hollow")));
        ch.fillBiomesFromNoise((a,b,c,s)->biome,w.getChunkSource().randomState().sampler());
        ch.setUnsaved(true);
        w.getChunkSource().chunkMap.resendBiomesForChunks(List.of(ch));
        Random rng=new Random(w.getSeed()^ch.getPos().toLong());
        for(int i=0;i<16;i++)for(int j=0;j<16;j++){
            int a=x*16+i-home.getX(),b=z*16+j-home.getZ();
            double r=Math.hypot(a,b+33);
            int top=w.getHeight(Heightmap.Types.WORLD_SURFACE,x*16+i,z*16+j)-home.getY();
            int base=ground(w,x*16+i,z*16+j)-home.getY();
            double edge=Math.min(r-13,Math.max(Math.abs(a)-10,Math.max(b-13,-b-7)));
            edge=Math.min(edge,Math.max(Math.abs(a)-3,Math.abs(b+14)-8));
            for(var st:stones)edge=Math.min(edge,Math.hypot(a-st[0],b-st[1])-1.6);
            double t=Math.min(1,Math.max(0,edge/8));
            if(t>=1&&top>base)continue;
            int y=(int)Math.round(base*t*t*(3-2*t));
            for(int k=top-1;k>=y;k--)put(w,a,k,b,AIR);
            for(int k=base-3;k<y-1;k++)put(w,a,k,b,DIRT);
            Block soil=r>12&&r<13?MOSSY_STONE_BRICKS:Math.abs(a)<2&&b<-5&&b>-21?ROOTED_DIRT:rng.nextInt(5)==0?PODZOL:GRASS_BLOCK;
            put(w,a,y-1,b,soil);
            if(r<15||Math.abs(a)<12&&b>=-9&&b<=14||Math.abs(a)<3&&b>=-21&&b<0)continue;
            if(t>.3&&i%5==2&&j%5==2&&rng.nextInt(4)!=0){
                int height=5+rng.nextInt(7);
                for(int k=0;k<height;k++)put(w,a,y+k,b,DARK_OAK_LOG);
                for(int k=-2;k<=2;k++)for(int l=-2;l<=2;l++)for(int m=-2;m<=1;m++)
                    if(k*k+l*l+m*m<8&&(k!=0||l!=0||m>=0))
                        w.setBlock(home.offset(a+k,y+height+m,b+l),DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
            }else if(rng.nextInt(160)==0)put(w,a,y,b,Clover.POT.get());
            else if(rng.nextInt(6)==0)put(w,a,y,b,FERN);
        }
        if(++built==24){
            for(var st:stones){
                int a=st[0],b=st[1];
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)for(int y=0;y<4;y++)put(w,a+i,y,b+j,AIR);
                put(w,a,0,b,CHISELED_STONE_BRICKS);put(w,a,1,b,BARREL);put(w,a,2,b,SOUL_LANTERN);
            }
            house(w);Rite.kettle(w,home);
        }
        setDirty();
    }
    void put(ServerLevel w,int x,int y,int z,Block block){w.setBlock(home.offset(x,y,z),block.defaultBlockState(),2);}
    void stair(ServerLevel w,int x,int y,int z,Block block,Direction dir){
        w.setBlock(home.offset(x,y,z),block.defaultBlockState().setValue(StairBlock.FACING,dir),2);
    }
    void beam(ServerLevel w,int x,int y,int z,Direction.Axis axis){
        w.setBlock(home.offset(x,y,z),DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis),2);
    }
    void lamp(ServerLevel w,int x,int y,int z){
        w.setBlock(home.offset(x,y,z),LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),2);
    }
    void house(ServerLevel w){
        for(int x=-8;x<=8;x++)for(int z=-5;z<=8;z++){
            put(w,x,3,z,z==8||Math.abs(x)==8?DARK_OAK_PLANKS:SPRUCE_PLANKS);
            if(z>5)continue;
            put(w,x,8,z,SPRUCE_PLANKS);
            if(Math.abs(x)==8||Math.abs(z)==5){
                int ceiling=Math.abs(x)==8?18-Math.abs(z):z==5?Math.max(13,17-Math.abs(x+4)):13;
                for(int y=4;y<ceiling;y++){
                    boolean pane=(y==5||y==6||y==10||y==11)&&(Math.abs(z)<3||x>=-6&&x<=-3||x>=2&&x<=6)
                        ||z==5&&Math.abs(x+4)<=1&&y>=13&&y<=14;
                    put(w,x,y,z,pane?GLASS:y>=13?SPRUCE_PLANKS:OAK_PLANKS);
                    if(y==7||y==12)beam(w,x,y,z,Math.abs(x)==8?Direction.Axis.Z:Direction.Axis.X);
                }
            }
        }
        for(int x:new int[]{-8,-1,1,7,8})for(int z:new int[]{-5,5})
            for(int y=-1;y<=12;y++)put(w,x,y,z,y<1?MOSSY_COBBLESTONE:DARK_OAK_LOG);
        for(int x:new int[]{-8,0,8})for(int z:new int[]{0,8})for(int y=-1;y<=2;y++)
            put(w,x,y,z,y==0?STONE_BRICKS:DARK_OAK_LOG);
        for(int x=-10;x<=10;x++)for(int z=-7;z<=7;z++){
            int main=18-Math.abs(z),gable=17-Math.abs(x+4);
            boolean cross=z>=1&&x>=-9&&x<=1&&gable>=main;
            int y=cross?gable:main;
            boolean edge=Math.abs(x)>=9||Math.abs(z)>=6||cross&&(x==-9||x==1);
            if((cross&&x==-4)||(!cross&&z==0)){
                beam(w,x,y,z,cross?Direction.Axis.Z:Direction.Axis.X);
                put(w,x,y+1,z,DEEPSLATE_TILE_SLAB);
            }else{
                Direction up=cross?(x<-4?Direction.EAST:Direction.WEST):(z>0?Direction.NORTH:Direction.SOUTH);
                stair(w,x,y,z,edge?DEEPSLATE_BRICK_STAIRS:DEEPSLATE_TILE_STAIRS,up);
            }
            put(w,x,y-1,z,edge?DARK_OAK_PLANKS:SPRUCE_PLANKS);
            if(cross&&z>5&&gable>main)for(int k=main;k<gable-1;k++)
                if(Math.abs(x+4)==4)put(w,x,k,z,DARK_OAK_PLANKS);
        }
        for(int x=-8;x<=0;x++)beam(w,x,12,6,Direction.Axis.X);
        for(int x:new int[]{-7,-1})put(w,x,13,6,DARK_OAK_LOG);
        for(int x:new int[]{-6,-2})lamp(w,x,11,6);
        for(int x:new int[]{-8,1,8}){
            for(int y=4;y<=9;y++)put(w,x,y,7,DARK_OAK_LOG);
            for(int z=5;z<=7;z++)beam(w,x,9,z,Direction.Axis.Z);
        }
        for(int x=-9;x<=9;x++){
            beam(w,x,9,7,Direction.Axis.X);
            for(int z=6;z<=8;z++)stair(w,x,17-z,z,z==8?DEEPSLATE_BRICK_STAIRS:SPRUCE_STAIRS,Direction.NORTH);
            if(x>=-8&&x<=8&&(x<3||x>5))put(w,x,4,8,DARK_OAK_FENCE);
        }
        for(int x:new int[]{-7,0,7})lamp(w,x,8,7);
        for(int x:new int[]{-8,8})for(int z=6;z<=7;z++)put(w,x,4,z,DARK_OAK_FENCE);
        for(int i=0;i<4;i++){
            for(int x=3;x<=5;x++)stair(w,x,3-i,9+i,SPRUCE_STAIRS,Direction.NORTH);
            for(int x=-1;x<=1;x++)stair(w,x,3-i,-6-i,SPRUCE_STAIRS,Direction.SOUTH);
            for(int x:new int[]{2,6}){
                for(int y=0;y<=4-i;y++)put(w,x,y,9+i,DARK_OAK_LOG);
                if(i==0||i==3)put(w,x,5-i,9+i,LANTERN);
            }
        }
        for(int y=4;y<=6;y++){put(w,0,y,-5,AIR);put(w,4,y,5,AIR);}
        for(int y=4;y<=5;y++)w.setBlock(home.offset(4,y,5),SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.HALF,y==4?net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER:net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),2);
        for(int x=-6;x<=-2;x++){
            put(w,x,4,7,SPRUCE_SLAB);
            put(w,x,5,8,x%2==0?POTTED_AZURE_BLUET:POTTED_POPPY);
            put(w,x,4,-4,x==-4?CRAFTING_TABLE:x==-5?SMOKER:BARREL);
            put(w,x,5,-4,x==-4?BREWING_STAND:x==-6?POTTED_FERN:LANTERN);
        }
        // Stone hearth and flue
        for(int z=-2;z<=2;z++){
            for(int y=4;y<=7;y++)put(w,-8,y,z,STONE_BRICKS);
            for(int y=4;y<=6;y++)put(w,-7,y,z,Math.abs(z)>1?COBBLESTONE:y==6?STONE_BRICKS:AIR);
            put(w,-6,4,z,STONE_BRICK_SLAB);
        }
        put(w,-7,4,0,CAMPFIRE);put(w,-7,5,0,IRON_BARS);
        for(int y=7;y<=19;y++)put(w,-7,y,0,y%3==0?COBBLESTONE:STONE_BRICKS);
        put(w,-7,20,0,CAMPFIRE);put(w,-7,21,0,DEEPSLATE_BRICK_SLAB);
        for(int z=-2;z<=2;z++){
            for(int x=-5;x<=-2;x++)put(w,x,4,z,Math.abs(z)==2?BROWN_CARPET:GREEN_CARPET);
            if(Math.abs(z)<2){
                put(w,-4,4,z,DARK_OAK_PLANKS);
                stair(w,-3,4,z,SPRUCE_STAIRS,Direction.EAST);
            }
        }
        put(w,-4,5,0,LANTERN);put(w,-4,5,1,FLOWER_POT);put(w,-4,5,-1,POTTED_LILY_OF_THE_VALLEY);
        for(int x=-7;x<=-2;x++){put(w,x,4,4,BARREL);put(w,x,5,4,x==-6?LANTERN:x==-3?POTTED_FERN:AIR);}
        for(int x=2;x<=4;x++)for(int y=4;y<=6;y++)put(w,x,y,-4,BOOKSHELF);
        put(w,3,4,-2,LECTERN);put(w,2,4,0,JUKEBOX);put(w,2,5,0,POTTED_RED_MUSHROOM);
        for(int x:new int[]{-5,3})for(int z:new int[]{-2,2})lamp(w,x,7,z);
        for(int z=-4;z<=4;z++)put(w,0,4,z,GREEN_CARPET);
        for(int x=6;x<=7;x++)for(int i=0;i<5;i++){
            for(int y=4;y<4+i;y++)put(w,x,y,2-i,SPRUCE_PLANKS);
            stair(w,x,4+i,2-i,SPRUCE_STAIRS,Direction.NORTH);
            if(i>=1&&i<4)put(w,x,8,2-i,AIR);
        }
        for(int z=-2;z<=2;z++)put(w,5,9,z,SPRUCE_FENCE);
        for(int x=-6;x<=4;x++)for(int z=-1;z<=1;z++)if(x!=-1)put(w,x,9,z,Math.abs(z)==1?LIGHT_GRAY_CARPET:WHITE_CARPET);
        for(int x:new int[]{-5,-4})for(int i=0;i<2;i++)
            w.setBlock(home.offset(x,9,-2-i),WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH).setValue(BedBlock.PART,i==0?net.minecraft.world.level.block.state.properties.BedPart.FOOT:net.minecraft.world.level.block.state.properties.BedPart.HEAD),2);
        for(int x:new int[]{-6,-3}){
            put(w,x,9,-3,BARREL);put(w,x,10,-3,LANTERN);
            for(int z:new int[]{-4,-1})for(int y=9;y<13;y++)put(w,x,y,z,DARK_OAK_FENCE);
        }
        for(int z=-4;z<=-1;z++)for(int k=-6;k<=-3;k++)put(w,k,12,z,GREEN_WOOL);
        for(int z=-4;z<=4;z++)if(Math.abs(z)>1)for(int y=9;y<=12;y++)put(w,-1,y,z,y==12?DARK_OAK_LOG:BOOKSHELF);
        for(int x=-7;x<=7;x++)for(int z:new int[]{-3,3})beam(w,x,13,z,Direction.Axis.X);
        for(int x:new int[]{-4,2,5})lamp(w,x,12,3);
        for(int x=1;x<=5;x++){
            put(w,x,9,4,x==3?CRAFTING_TABLE:BARREL);
            put(w,x,10,4,x==1?AMETHYST_CLUSTER:x==4?BREWING_STAND:x==5?LANTERN:POTTED_ALLIUM);
        }
        for(int x=1;x<=4;x++)for(int y=9;y<=11;y++)put(w,x,y,-4,BOOKSHELF);
        put(w,2,9,-2,ENCHANTING_TABLE);put(w,4,9,-2,CHEST);put(w,-4,9,3,LECTERN);
        for(int z=-12;z>=-20;z-=4){put(w,2,0,z,SPRUCE_FENCE);put(w,2,1,z,SOUL_LANTERN);}
        var npc=Clover.SEER.get().create(w);npc.moveTo(home.offset(-2,4,0),0,0);w.addFreshEntity(npc);
    }
}
