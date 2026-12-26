package me.barbieloth.silentwars.chat;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.barbieloth.silentwars.signal.Callsigns;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public class CallsignCommand {
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("callsign")
                .executes(ctx -> show(ctx.getSource()))
                .then(Commands.literal("off").executes(ctx -> remove(ctx.getSource())))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> set(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));
    }

    private static int show(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        String name = Callsigns.get(source.getServer()).of(player.getUUID());
        player.sendSystemMessage(name == null
                ? Component.translatable("message.silentwars.callsign.none")
                : Component.translatable("message.silentwars.callsign.current", name));
        return 1;
    }

    private static int remove(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Callsigns.get(source.getServer()).remove(player.getUUID());
        player.sendSystemMessage(Component.translatable("message.silentwars.callsign.none"));
        return 1;
    }

    private static int set(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!name.matches("[\\p{L}\\p{N}_-]{2,16}")
                || name.equalsIgnoreCase("Неизвестный") || name.equalsIgnoreCase("Unknown")) {
            source.sendFailure(Component.translatable("message.silentwars.callsign.invalid"));
            return 0;
        }
        if (!Callsigns.get(source.getServer()).set(player.getUUID(), name)) {
            source.sendFailure(Component.translatable("message.silentwars.callsign.taken"));
            return 0;
        }
        player.sendSystemMessage(Component.translatable("message.silentwars.callsign.current", name));
        return 1;
    }
}