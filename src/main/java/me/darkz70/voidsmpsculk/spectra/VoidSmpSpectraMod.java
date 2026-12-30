package me.darkz70.voidsmpsculk.spectra;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.v1.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * VoidSMP: Власть Спектры (Fabric, корень репозитория, пакет voidsmpsculk.spectra).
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
                            .requires(src -> src.hasPermissionLevel(2))
                            .then(argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                                    .executes(ctx -> {
                                        ServerPlayerEntity target = net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx, "player");
                                        target.getInventory().insertStack(new ItemStack(SpectraItems.SPECTRA_POWER));
                                        ctx.getSource().sendFeedback(() -> Text.translatable("spectra.msg.given", target.getName().getString()), true);
                                        target.sendMessage(Text.translatable("spectra.msg.received"), false);
                                        return 1;
                                    }))
                            .executes(ctx -> {
                                ServerPlayerEntity self = ctx.getSource().getPlayerOrThrow();
                                self.getInventory().insertStack(new ItemStack(SpectraItems.SPECTRA_POWER));
                                return 1;
                            }))
                    .then(literal("info").executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                        SpectraArmyData army = SpectraStore.getOrCreate(player.getUuid());
                        ctx.getSource().sendFeedback(() -> Text.literal(
                                "§5Власть Спектры §7| бойцов: " + army.soldierCount() + "/35"
                                        + " | генерал: " + (army.generalAlive() ? "жив" : "мёртв")
                                        + " | база: " + (army.base != null ? "задана" : "нет")), false);
                        return 1;
                    }))
                    .then(literal("menu").executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                        SpectraArmyData army = SpectraStore.getOrCreate(player.getUuid());
                        SpectraManager.sendSnapshot(player, army, true);
                        return 1;
                    }))
                    .then(literal("help").executes(ctx -> {
                        ctx.getSource().sendFeedback(() -> Text.literal(
                                "§5/spectra give [игрок] §7- выдать Власть Спектры\n"
                                        + "§5/spectra menu §7- открыть меню (или клавиша G)\n"
                                        + "§5/spectra info §7- состояние армии"), false);
                        return 1;
                    })));
        });
    }
}
