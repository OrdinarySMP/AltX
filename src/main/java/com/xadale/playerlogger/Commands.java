package com.xadale.playerlogger;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.xadale.playerlogger.commands.CommandPurgeIp;
import com.xadale.playerlogger.commands.CommandPurgePlayer;
import com.xadale.playerlogger.commands.HandleAltsCommand;
import com.xadale.playerlogger.commands.ListIpsWithMultiplePlayers;
import java.util.function.Predicate;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;

public class Commands {

  private final PlayerLogger altx;

  public Commands(PlayerLogger altx) {
    this.altx = altx;
  }

  private static final SuggestionProvider<CommandSourceStack> ONLINE_PLAYERS =
      SuggestionProviders.serverOnly(
          (server, context, builder) -> {
            String partialQuery = builder.getRemaining().toLowerCase();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
              String playerName = player.getName().getString();
              if (playerName.toLowerCase().startsWith(partialQuery)) {
                builder.suggest(playerName);
              }
            }
            return builder.buildFuture();
          });

  private static Predicate<CommandSourceStack> require(String permission, PermissionLevel level) {
    return PermissionPredicates.custom(
        context -> {
          // The context's typed getters aren't reliable (a player's context returns its plain
          // CommandSource under COMMAND_SOURCE_STACK), so check the actual types.
          Object source = context.get(PermissionContext.COMMAND_SOURCE_STACK);
          if (source instanceof CommandSourceStack stack) {
            return Permissions.check(stack, permission, level);
          }
          Object entity = context.get(PermissionContext.ENTITY);
          if (entity instanceof Entity e) {
            return Permissions.check(e, permission, level);
          }
          return context.permissionLevel().isEqualOrHigherThan(level);
        },
        false);
  }

  public void register() {
    // Register the command
    CommandRegistrationCallback.EVENT.register(
        (dispatcher, registryAccess, environment) -> {
          // Root command AltX
          dispatcher.register(
              net.minecraft.commands.Commands.literal("altx")
                  .requires(require("altx.command", PermissionLevel.ADMINS))
                  .executes(
                      context -> {
                        StringBuilder help = new StringBuilder();
                        help.append("§bAltX by MrCookiePrincess");
                        help.append("\n§3Commands:");
                        help.append("\n§b/altx §fShows a list of available AltX commands");

                        final CommandSourceStack source = context.getSource();

                        if (Permissions.check(source, "altx.list", PermissionLevel.ADMINS)) {
                          help.append(
                              "\n§b/altx list §fShows a list of players using the same IP address");
                        }

                        if (Permissions.check(source, "altx.trace", PermissionLevel.ADMINS)) {
                          help.append(
                              "\n§b/altx trace <player> §fShows all players on given players IP address");

                          if (Permissions.check(source, "altx.viewips", PermissionLevel.ADMINS)) {
                            help.append(
                                "\n§b/altx trace <ip> §fShows all players on given IP address");
                          }
                        }

                        if (Permissions.check(source, "altx.purge.ip", PermissionLevel.ADMINS)) {
                          help.append(
                              "\n§b/altx purge <ip> §fDeletes all instances of <ip> from the database");
                        }

                        if (Permissions.check(source, "altx.purge.player", PermissionLevel.ADMINS)) {
                          help.append(
                              "\n§b/altx purge <player> §fDeletes all instances of <player> from the database");
                        }

                        help.append("\n§3Special thanks to the Ordinary SMP team!");

                        source.sendSuccess(() -> Component.literal(help.toString()), false);

                        return 1; // Return success
                      })

                  // Command Trace
                  .then(
                      net.minecraft.commands.Commands.literal("trace")
                          .requires(require("altx.trace", PermissionLevel.ADMINS))
                          .then(
                              net.minecraft.commands.Commands.argument(
                                      "query", StringArgument.string())
                                  .suggests(ONLINE_PLAYERS)
                                  .executes(
                                      (context) ->
                                          HandleAltsCommand.execute(
                                              context, this.altx.getLogFile()))))

                  // Command list
                  .then(
                      net.minecraft.commands.Commands.literal("list")
                          .requires(require("altx.list", PermissionLevel.ADMINS))
                          .executes(
                              (context) ->
                                  ListIpsWithMultiplePlayers.execute(
                                      context, this.altx.getLogFile())))

                  // Command purge
                  .then(
                      net.minecraft.commands.Commands.literal("purge")

                          // Purge Player
                          .then(
                              net.minecraft.commands.Commands.literal("player")
                                  .requires(require("altx.purge.player", PermissionLevel.ADMINS))
                                  .then(
                                      net.minecraft.commands.Commands.argument(
                                              "player", StringArgument.word())
                                          .suggests(ONLINE_PLAYERS)
                                          .executes(
                                              (context) ->
                                                  CommandPurgePlayer.execute(
                                                      context,
                                                      StringArgument.getString(
                                                          context, "player"),
                                                      this.altx.getLogFile()))))

                          // Purge IP
                          .then(
                              net.minecraft.commands.Commands.literal("ip")
                                  .requires(require("altx.purge.ip", PermissionLevel.ADMINS))
                                  .then(
                                      net.minecraft.commands.Commands.argument(
                                              "ip", StringArgument.greedyString())
                                          .executes(
                                              (context) ->
                                                  CommandPurgeIp.execute(
                                                      context,
                                                      StringArgument.getString(context, "ip"),
                                                      this.altx.getLogFile()))))));
        });
  }
}
