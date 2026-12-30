package me.darkz70.voidsmpsculk.spectra;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * VoidSMP: Власть Спектры (Fabric, mojmap-имена под Minecraft 26.x).
 */
public class VoidSmpSpectraMod implements ModInitializer {

    @Override
    public void onInitialize() {
        SpectraItems.register();
        SpectraEntities.register();
        FabricDefaultAttributeRegistry.register(SpectraEntities.SPECTRA_SOLDIER, SpectraSoldierEntity.createAttributes());

        SpectraPayloads.registerTypes();
        SpectraManager.registerEvents();

        ServerLifecycleEvents.SERVER_STARTED.register(SpectraStore::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(SpectraStore::save);
        ServerTickEvents.END_SERVER_TICK.register(SpectraManager::tickServer);

        registerCommands();
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(literal("spectra")
                    .then(literal("give")
                            // 26.4: .requires(Predicate-лямбда) выбрасывает UnsupportedOperationException при регистрации команд
                            // (краш при создании мира). Permission-API уточняется отдельно; пока без ограничения доступа.
                            .then(argument("player", EntityArgument.player())
                                    .executes(ctx -> {
                                        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                        target.getInventory().add(new ItemStack(SpectraItems.SPECTRA_POWER));
                                        ctx.getSource().sendSuccess(() -> Component.translatable("spectra.msg.given", target.getName().getString()), true);
                                        target.sendSystemMessage(Component.translatable("spectra.msg.received"));
                                        return 1;
                                    }))
                            .executes(ctx -> {
                                ServerPlayer self = ctx.getSource().getPlayer();
                                if (self == null) return 0;
                                self.getInventory().add(new ItemStack(SpectraItems.SPECTRA_POWER));
                                return 1;
                            }))
                    .then(literal("info").executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayer();
                        if (player == null) return 0;
                        SpectraArmyData army = SpectraStore.getOrCreate(player.getUUID());
                        ctx.getSource().sendSuccess(() -> Component.literal(
                                "§5Власть Спектры §7| бойцов: " + army.soldierCount() + "/35"
                                        + " | генерал: " + (army.generalAlive() ? "жив" : "мёртв")
                                        + " | база: " + (army.base != null ? "задана" : "нет")), false);
                        return 1;
                    }))
                    .then(literal("menu").executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayer();
                        if (player == null) return 0;
                        SpectraArmyData army = SpectraStore.getOrCreate(player.getUUID());
                        SpectraManager.sendSnapshot(player, army, true);
                        return 1;
                    }))
                    .then(literal("help").executes(ctx -> {
                        ctx.getSource().sendSuccess(() -> Component.literal(
                                "§5/spectra give [игрок] §7- выдать Власть Спектры\n"
                                        + "§5/spectra menu §7- открыть меню (или клавиша G)\n"
                                        + "§5/spectra info §7- состояние армии"), false);
                        return 1;
                    })));
        });
    }
}
