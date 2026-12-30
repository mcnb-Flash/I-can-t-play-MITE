package name.icpm.feature.mob;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistry;

import name.icpm.ICPM;

/**
 * R196 地狱犬音效（{@code imported.mob.hellhound.*}）的 1.12.2 注册。
 *
 * <p>判决源 {@code EntityHellhound.java:66-84}：say / hurt / death 三个 living/hurt/death 音效，
 * 以及 {@code attackEntityAsMob} 命中后 40% 概率播放的 {@code breath}。
 * 1.6.4 直接用硬编码字符串，1.12.2 必须走 {@link SoundEvent} 注册表 + {@code sounds.json}。</p>
 *
 * <p>注册名保留 R196 的点分格式（{@code icpm:mob.hellhound.say}），与 sounds.json 键一一对应。
 * 音频取自 MITE 1.6.4 资源包 {@code sound/imported/mob/hellhound/} 原文件，未重采样。</p>
 */
public final class ICPMMobSounds {

    public static final SoundEvent HELLHOUND_SAY = reg("mob.hellhound.say");
    public static final SoundEvent HELLHOUND_HURT = reg("mob.hellhound.hurt");
    public static final SoundEvent HELLHOUND_DEATH = reg("mob.hellhound.death");
    public static final SoundEvent HELLHOUND_BREATH = reg("mob.hellhound.breath");

    private ICPMMobSounds() {
    }

    private static SoundEvent reg(String path) {
        ResourceLocation rl = new ResourceLocation(ICPM.MOD_ID, path);
        return new SoundEvent(rl).setRegistryName(rl);
    }

    @SubscribeEvent
    public static void registerSounds(RegistryEvent.Register<SoundEvent> event) {
        IForgeRegistry<SoundEvent> registry = event.getRegistry();
        registry.registerAll(HELLHOUND_SAY, HELLHOUND_HURT, HELLHOUND_DEATH, HELLHOUND_BREATH);
    }
}
