package name.icpm.feature.mob;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.world.World;

import name.icpm.feature.mob.creeper.EntityInfernalCreeper;
import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 生成期的「实体类替换」规则。
 *
 * <p>判决源 {@code WorldServer.java:594-599}（{@code getSuitableCreature} 内的分支）：</p>
 * <pre>
 * if (entity_class == EntityCreeper.class) {
 *     if (hasSkylight() &amp;&amp; !isDaytime() &amp;&amp; rand.nextInt(4) != 0 &amp;&amp; isOutdoors(x,y,z)) continue;
 *     if (rand.nextInt(40) &gt;= y &amp;&amp; rand.nextFloat() &lt; 0.5f) return EntityInfernalCreeper.class;
 * }
 * </pre>
 *
 * <p>{@code SpawnerAnimals.java:107-113} 的另两条替换：吸血蝙蝠在地下世界 1/6 变巨蝠
 * 由 {@code ICPMMobEvents.onEntityJoinWorld} 在 AMBIENT 生成链上承接（不经过本钩子）；
 * Longdead 1/6 变守卫（{@code :112-113}）在 2026-11-10 第八批接入本钩子。</p>
 *
 * @return null 表示 R196 的 {@code continue}（本次生成尝试作废），否则返回实际要生成的类
 */
public final class ICPMMobSpawnSubstitution {

    private ICPMMobSpawnSubstitution() {
    }

    public static Class<? extends EntityLiving> substitute(World world,
                                                            Class<? extends EntityLiving> chosen,
                                                            int x, int y, int z) {
        if (chosen == EntityCreeper.class) {
            // R196 WorldServer.java:596：夜间露天处 3/4 概率不放爬行者
            if (world.provider.hasSkyLight()
                    && !ICPMMoonPhase.isDaytime(world.getWorldTime())
                    && world.rand.nextInt(4) != 0
                    && name.icpm.feature.livestock.ICPMWorldScan.isOutdoors(world, x, y, z)) {
                return null;
            }
            // R196 WorldServer.java:597-599：越低越容易出地狱爬行者
            if (world.rand.nextInt(40) >= y && world.rand.nextFloat() < 0.5F) {
                return EntityInfernalCreeper.class;
            }
        }
        // R196 的 EntitySlime / EntityMagmaCube 本来就是 MITE 改写版（extends EntityCubic）；
        // 1.12.2 这两个是原版类，行为完全不同（原版坐跳、无溶解、无酸液），
        // 因此把生成期的类直接替换成 icpm 版本，保持 R196 的生成权重不变。
        // 注意 1.12.2 的 EntityMagmaCube 继承 EntitySlime，必须先判岩浆怪。
        if (chosen == net.minecraft.entity.monster.EntityMagmaCube.class) {
            return name.icpm.feature.cubic.EntityMiteMagmaCube.class;
        }
        if (chosen == net.minecraft.entity.monster.EntitySlime.class) {
            return name.icpm.feature.cubic.EntityMiteSlime.class;
        }
        // R196 SpawnerAnimals.java:112-113 getSubstituteClassToSpawn：
        // 生成长死者时 1/6 换成守卫，不额外加生成表（保持 40/1-2 的权重不变）。
        if (chosen == name.icpm.feature.underworld.EntityLongdead.class
                && world.rand.nextInt(6) == 0) {
            return name.icpm.feature.underworld.EntityLongdeadGuardian.class;
        }
        return chosen;
    }
}
