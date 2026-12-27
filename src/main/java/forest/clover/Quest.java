package forest.clover;

import net.minecraft.network.chat.Component;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class Quest {
    static void chat(Player p,String text){
        p.sendSystemMessage(Component.literal("§2☘ §7"+text));
    }
    static void say(ServerPlayer p,String clip,String line,float pitch){
        chat(p,(clip.equals("seer")?"§bMoira":"§6Leprechaun")+" §8» §f"+line);
        p.playNotifySound(Clover.AUDIO.get(clip).get(),SoundSource.VOICE,1,pitch);
    }
    static void stage(ServerPlayer p,int old,int now){
        int[] limits={16,36,56,76,100};
        String[] clips={"more","count","notice","pockets","hundred"};
        String[] lines={"Go on, take a little more!","I counted every ingot.","Thought I wouldn't notice?",
            "I can hear the gold in your pockets.","One hundred. Now I'm coming for you."};
        float[] pitch={.91f,.8f,.7f,1.02f,.86f};
        for(int i=4;i>=0;i--)if(old<limits[i]&&now>=limits[i]){
            say(p,clips[i],lines[i],pitch[i]);break;
        }
    }
    static int fee(Player p){return 1+2*Clover.data(p).getInt("bargains");}
    static void price(Player p){
        chat(p,"Drop gold at his feet. Still owed: §6"+(fee(p)-Clover.data(p).getInt("paid"))+"§7.");
    }
    static void note(ServerPlayer p){
        var book=new ItemStack(Items.WRITTEN_BOOK);
        var tag=book.getOrCreateTag();
        tag.putString("author","Moira");
        tag.putString("title","The Price of Luck");
        ListTag pages=new ListTag();
        for(String page:new String[]{
            "The first leaf is bait. Gold comes easily, but its owner counts every ingot. When you reach a hundred, he'll come for you.",
            "Drop gold at his feet. One ingot buys you time, then three, then five. Each reprieve costs two more. The forest cauldron only helps before the hunt.",
            "Right-click to throw the clover in the Overworld. It will guide you to my cottage and return to you. Only a dream can break the curse.\n\nMoira"}){
            pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
        }
        tag.put("pages",pages);
        if(!p.getInventory().add(book))p.drop(book,false);
        Clover.data(p).putBoolean("note",true);
        chat(p,"The note smells of damp moss. Right-click to throw the clover.");
    }
    static class Leaf extends Item {
        Leaf(){super(new Properties().rarity(Rarity.RARE).stacksTo(16));}
        public InteractionResultHolder<ItemStack> use(Level world,Player user,InteractionHand hand){
            var stack=user.getItemInHand(hand);
            if(world.dimension()!=Level.OVERWORLD){
                if(!world.isClientSide)chat(user,"The clover only responds in the Overworld.");
                return InteractionResultHolder.fail(stack);
            }
            if(!world.isClientSide){
                user.getCooldowns().addCooldown(this,60);
                var leaf=Clover.RELIC.get().create(world);
                leaf.setOwner(user);leaf.setItem(new ItemStack(this));
                leaf.setPos(user.getX(),user.getEyeY()-.1,user.getZ());
                var home=Wood.find((ServerPlayer)user);
                if(home==null)return InteractionResultHolder.fail(stack);
                var p=(ServerPlayer)user;
                int next=Rite.next(p);
                String label="Moira's cottage";
                if(next>=0&&Clover.data(p).getInt("step")==1){
                    home=Rite.site(home,next);label=Rite.names[next];
                }
                var dir=net.minecraft.world.phys.Vec3.atCenterOf(home).subtract(user.position()).multiply(1,0,1);
                leaf.setDeltaMovement(dir.normalize().scale(Math.min(.94,dir.length()/22)).add(0,.39,0));
                Clover.message((ServerPlayer)user,"☘  "+label+" · "+(int)dir.length()+" m");
                world.addFreshEntity(leaf);
                world.playSound(null,user.blockPosition(),SoundEvents.ENDER_PEARL_THROW,SoundSource.PLAYERS,.8f,1.3f);
            }
            return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
        }
    }
}
