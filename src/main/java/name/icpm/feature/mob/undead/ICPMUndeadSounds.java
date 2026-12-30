package name.icpm.feature.mob.undead;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.registries.IForgeRegistry;

import name.icpm.ICPM;

/**
 * R196 亡灵系生物音效（{@code imported.mob.{ghoul,wight,shadow}.*}）的 1.12.2 注册。
 *
 * <p>1.6.4 的音效名是硬编码的 {@code imported.mob.ghoul.say} 之类，1.12.2 必须走
 * {@link SoundEvent} 注册表 + {@code assets/icpm/sounds.json}。音频取自 MITE 1.6.4
 * 资源包 {@code sound/imported/mob/} 原文件，未做任何重采样。</p>
 *
 * <p>注册名刻意保留 R196 的点分格式（{@code icpm:mob.ghoul.say}），
 * 与 {@code sounds.json} 的键一一对应。</p>
 */
public final class ICPMUndeadSounds {

    public static final SoundEvent GHOUL_SAY = reg("mob.ghoul.say");
    public static final SoundEvent GHOUL_HURT = reg("mob.ghoul.hurt");
    public static final SoundEvent GHOUL_DEATH = reg("mob.ghoul.death");

    public static final SoundEvent WIGHT_SAY = reg("mob.wight.say");
    public static final SoundEvent WIGHT_HURT = reg("mob.wight.hurt");
    public static final SoundEvent WIGHT_DEATH = reg("mob.wight.death");

    public static final SoundEvent SHADOW_SAY = reg("mob.shadow.say");
    public static final SoundEvent SHADOW_HURT = reg("mob.shadow.hurt");
    public static final SoundEvent SHADOW_DEATH = reg("mob.shadow.death");

    private ICPMUndeadSounds() {
    }

    private static SoundEvent reg(String path) {
        ResourceLocation rl = new ResourceLocation(ICPM.MOD_ID, path);
        return new SoundEvent(rl).setRegistryName(rl);
    }

    @SubscribeEvent
    public static void registerSounds(RegistryEvent.Register<SoundEvent> event) {
        IForgeRegistry<SoundEvent> registry = event.getRegistry();
        registry.registerAll(GHOUL_SAY, GHOUL_HURT, GHOUL_DEATH,
                WIGHT_SAY, WIGHT_HURT, WIGHT_DEATH,
                SHADOW_SAY, SHADOW_HURT, SHADOW_DEATH);
    }
}
