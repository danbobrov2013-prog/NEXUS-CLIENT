package dev.nexus.client.gui;

import com.mojang.brigadier.CommandDispatcher;
import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.HudManager;
import dev.nexus.client.module.KeybindManager;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Client-only confirmation and keybind-conflict commands. */
public final class NexusChatCommands {
    private static long confirmationDeadline;
    private static String pendingAction = "";
    private static ModuleCategory pendingCategory;

    private NexusChatCommands() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("nexus")
                    .then(ClientCommandManager.literal("confirm")
                            .then(ClientCommandManager.literal("reset")
                                    .executes(context -> confirmReset(context.getSource()::sendFeedback)))
                            .then(ClientCommandManager.literal("category")
                                    .executes(context -> confirmCategory(context.getSource()::sendFeedback))))
                    .then(ClientCommandManager.literal("replace")
                            .then(ClientCommandManager.argument("moduleId",
                                    com.mojang.brigadier.arguments.StringArgumentType.word())
                                    .executes(context -> replaceKeybind(
                                            com.mojang.brigadier.arguments.StringArgumentType.getString(
                                                    context, "moduleId"),
                                            context.getSource()::sendFeedback))))
                    .then(ClientCommandManager.literal("cancel")
                            .executes(context -> cancel(context.getSource()::sendFeedback))));
        });
    }

    public static void armResetAll() {
        arm("reset", null,
                "Введите /nexus confirm reset в течение 5 секунд для подтверждения");
    }

    public static void armResetCategory(ModuleCategory category) {
        if (category == null) return;
        arm("category", category,
                "Введите /nexus confirm category в течение 5 секунд для подтверждения сброса "
                        + category.title());
    }

    private static void arm(String action, ModuleCategory category, String message) {
        pendingAction = action;
        pendingCategory = category;
        confirmationDeadline = System.currentTimeMillis() + 5000L;
        tell(message);
    }

    private static int confirmReset(java.util.function.Consumer<Component> feedback) {
        if (!isPending("reset")) {
            feedback.accept(Component.literal("[NEXUS] Подтверждение отсутствует или истекло."));
            clearPending();
            return 0;
        }
        NexusClient.MODULES.resetAllToDefaults();
        HudManager.INSTANCE.resetPositions();
        HudManager.INSTANCE.save();
        if (NexusClient.CONFIG_PROFILES != null) {
            NexusClient.CONFIG_PROFILES.saveProfile(NexusClient.CONFIG_PROFILES.activeProfile());
        }
        clearPending();
        feedback.accept(Component.literal("[NEXUS] Настройки возвращены к значениям по умолчанию."));
        return 1;
    }

    private static int confirmCategory(java.util.function.Consumer<Component> feedback) {
        if (!isPending("category") || pendingCategory == null) {
            feedback.accept(Component.literal("[NEXUS] Подтверждение отсутствует или истекло."));
            clearPending();
            return 0;
        }
        String label = pendingCategory.title();
        NexusClient.MODULES.resetCategory(pendingCategory);
        clearPending();
        feedback.accept(Component.literal("[NEXUS] Категория " + label + " сброшена."));
        return 1;
    }

    private static int replaceKeybind(String moduleId,
                                     java.util.function.Consumer<Component> feedback) {
        KeybindManager manager = NexusClient.KEYBINDS;
        if (manager == null || !manager.confirmConflictReplacement(moduleId)) {
            feedback.accept(Component.literal("[NEXUS] Конфликт не найден или ID не совпадает."));
            return 0;
        }
        feedback.accept(Component.literal("[NEXUS] Бинд назначен."));
        return 1;
    }

    private static int cancel(java.util.function.Consumer<Component> feedback) {
        clearPending();
        if (NexusClient.KEYBINDS != null) NexusClient.KEYBINDS.cancelConflictReplacement();
        feedback.accept(Component.literal("[NEXUS] Операция отменена."));
        return 1;
    }

    private static boolean isPending(String action) {
        return action.equals(pendingAction) && System.currentTimeMillis() <= confirmationDeadline;
    }

    private static void clearPending() {
        pendingAction = "";
        pendingCategory = null;
        confirmationDeadline = 0L;
    }

    public static void tell(String message) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.gui != null) mc.gui.getChat().addClientSystemMessage(Component.literal(message));
        });
    }
}
