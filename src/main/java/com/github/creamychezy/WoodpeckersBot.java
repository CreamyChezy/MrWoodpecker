package com.github.creamychezy;

import org.javacord.api.DiscordApi;
import org.javacord.api.DiscordApiBuilder;
import org.javacord.api.entity.intent.Intent;
import org.javacord.api.interaction.*;
import java.util.Arrays;
import java.util.Optional;

public class WoodpeckersBot {

    static void main(String[] args) {
        DatabaseManager.initializeDatabase();
        DatabaseManager.dumpTable();

        DiscordApi api = new DiscordApiBuilder()
                .setToken(SuperSecretStrings.getToken())
                .addIntents(Intent.MESSAGE_CONTENT)
                .login().join();

        System.out.println("Bot online!");

        // Initialize '/ped item' command and its subcommands
        SlashCommand pedItem = SlashCommand.with("ped", "Item management",
                Arrays.asList(
                        SlashCommandOption.createWithOptions(SlashCommandOptionType.SUB_COMMAND_GROUP, "item", "Item management",
                    Arrays.asList(
                            SlashCommandOption.createWithOptions(SlashCommandOptionType.SUB_COMMAND, "loan", "Log your name + the item and its Wynntils encoding loaned from guild bank",
                                    Arrays.asList(
                                            SlashCommandOption.create(SlashCommandOptionType.STRING, "IGN", "Your Minecraft name", true),
                                            SlashCommandOption.create(SlashCommandOptionType.STRING, "Item", "Name of item", true),
                                            SlashCommandOption.create(SlashCommandOptionType.STRING, "ItemData", "Wynntils encoded data of item being loaned", true)
                                    )),

                            SlashCommandOption.createWithOptions(SlashCommandOptionType.SUB_COMMAND, "return", "Log your name + the item and its Wynntils encoding returned to guild bank",
                                    Arrays.asList(
                                            SlashCommandOption.create(SlashCommandOptionType.STRING, "IGN", "Your Minecraft name", true),
                                            SlashCommandOption.create(SlashCommandOptionType.STRING, "Item", "Name of item", true),
                                            SlashCommandOption.create(SlashCommandOptionType.STRING, "ItemData", "Wynntils encoded data of item being loaned", true)
                                    )),

                            SlashCommandOption.create(SlashCommandOptionType.SUB_COMMAND, "view", "View currently loaned items"),
                            SlashCommandOption.create(SlashCommandOptionType.SUB_COMMAND, "reset", "ADMIN ONLY: Clear all active loans")

                        ))))
                .createGlobal(api)
                .join();

        // Initialize '/ped item' listener
        api.addSlashCommandCreateListener(event -> {
            SlashCommandInteraction interaction = event.getSlashCommandInteraction();
            if (!interaction.getCommandName().equals("ped")) return;

            interaction.getOptionByName("item").ifPresent(itemGroup -> {
                // 'View' subcommand
                if (itemGroup.getOptionByName("view").isPresent()) {
                    String history = DatabaseManager.getGlobalInventory();
                    interaction.createImmediateResponder()
                            .setContent(history)
                            .respond();
                    return;
                }
                // 'Reset' subcommand
                if (itemGroup.getOptionByName("reset").isPresent()) {
                    boolean isAdmin = interaction.getServer().map(server ->
                            server.isAdmin(interaction.getUser()) // Checks for admin permission
                    ).orElse(false);

                    if (isAdmin) {
                        DatabaseManager.clearAllLoans();
                        interaction.createImmediateResponder()
                                .setContent("All active loans have been marked as returned.")
                                .respond();
                    } else {
                        interaction.createImmediateResponder()
                                .setContent("You don't have permission to do that!")
                                .respond();
                    }
                    return;
                }

                // 'Loan' and 'return' subcommands
                Optional<SlashCommandInteractionOption> actionSub = itemGroup.getOptions().stream()
                        .filter(opt -> opt.getName().equals("loan") || opt.getName().equals("return"))
                        .findFirst();

                actionSub.ifPresent(sub -> {
                    String actionType = sub.getName();
                    String ign = sub.getOptionByName("IGN").flatMap(SlashCommandInteractionOption::getStringValue).orElse("N/A");
                    String item = sub.getOptionByName("Item").flatMap(SlashCommandInteractionOption::getStringValue).orElse("N/A");
                    String itemData = sub.getOptionByName("ItemData").flatMap(SlashCommandInteractionOption::getStringValue).orElse("N/A");

                    DatabaseManager.saveTransaction(interaction.getUser().getIdAsString(), ign, actionType, item, itemData);

                    interaction.createImmediateResponder()
                            .setContent("Successfully logged `" + item + " " + itemData + "` " + actionType + " for `" + ign + "`")
                            .respond();
                });
            });
        });
    }
}