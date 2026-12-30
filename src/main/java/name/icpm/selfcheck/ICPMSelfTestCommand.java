package name.icpm.selfcheck;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

import java.util.Collections;
import java.util.List;

/**
 * {@code /icpm_selftest}（别名 {@code /ics}）—— 手动触发 mixin 注入自检。
 * 详见 {@link ICPMSelfTest}。权限等级 2（op）即可执行。
 */
public class ICPMSelfTestCommand extends CommandBase {

    @Override
    public String getName() {
        return "icpm_selftest";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/icpm_selftest";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        ICPMSelfTest.run(server, sender, false);
    }

    @Override
    public List<String> getAliases() {
        return Collections.singletonList("ics");
    }
}
