package com.underworld.mod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.underworld.mod.core.*;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.function.BiFunction;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** Text interface for every gameplay action until the screens exist. */
final class Commands {
    private Commands() {}

    private interface Action {
        String run(CommandContext<ServerCommandSource> c, Simulation sim, int playerLot);
    }

    static void register(CommandDispatcher<ServerCommandSource> d) {
        d.register(literal("uw")
            .then(literal("start").requires(s -> s.hasPermissionLevel(2)).executes(c -> start(c, false))
                .then(literal("confirm").executes(c -> start(c, true))))
            .then(simple("status", (c, s, lot) -> String.format(Locale.ROOT,
                "Day %d %02d:%02d | cash %d | reputation %.0f | clean %d | orders %d | suspicion %.0f",
                s.day() + 1, s.minuteOfDay() / 60, s.minuteOfDay() % 60, s.shop.cash, s.shop.reputation,
                s.shop.cleanliness, s.shop.orders.size(), s.underground.suspicion)))
            .then(simple("npcs", (c, s, lot) -> {
                StringBuilder b = new StringBuilder();
                for (Npc n : s.npcs) b.append(n.id).append(". ").append(n.name).append(" (")
                    .append(n.job).append(", ").append(n.activity).append(")\n");
                return b.toString().trim();
            }))
            .then(simple("report", (c, s, lot) -> s.shop.reports.isEmpty() ? "No business day has closed yet."
                : s.shop.reports.get(s.shop.reports.size() - 1).toString()))
            .then(withPerson("profile", (c, s, lot) -> {
                Npc n = s.npc(person(c));
                Relationship r = s.relation(Simulation.PLAYER, n.id);
                String known = r.familiarity >= 20 ? " | likes " + n.favourite + " | " + n.traits : "";
                return n.name + " | " + n.job + " | " + n.activity + " | " + n.mood + " | " + r.level() + known;
            }))
            .then(withPerson("hire", (c, s, lot) -> s.hire(person(c)) ? "Hired." : "They can't be hired."))
            .then(withPerson("raise", (c, s, lot) -> s.giveRaise(person(c)) ? "Raise given." : "That person does not work for you."))
            .then(literal("restock").then(argument("pizza", StringArgumentType.word())
                .then(argument("amount", IntegerArgumentType.integer(1, 64)).executes(c -> run(c, (x, s, lot) ->
                    s.shop.restock(pizza(x), IntegerArgumentType.getInteger(x, "amount"))
                        ? "Restocked." : "Not enough cash or unknown pizza.")))))
            .then(literal("price").then(argument("pizza", StringArgumentType.word())
                .then(argument("amount", IntegerArgumentType.integer(1, 100)).executes(c -> run(c, (x, s, lot) -> {
                    s.shop.price.put(pizza(x), IntegerArgumentType.getInteger(x, "amount"));
                    return "Price updated.";
                })))))
            .then(literal("toggle").then(argument("pizza", StringArgumentType.word()).executes(c -> run(c, (x, s, lot) -> {
                Types.Pizza p = pizza(x);
                if (!s.shop.enabled.remove(p)) s.shop.enabled.add(p);
                return "Menu: " + s.shop.enabled;
            }))))
            .then(simple("cook", (c, s, lot) -> {
                if (!inShop(s, lot)) return "You need to be in the pizza shop.";
                if (s.shop.orders.stream().noneMatch(o -> o.state == Shop.State.WAITING)) return "No orders waiting.";
                s.cook(2, 100);
                return "The pizza is ready.";
            }))
            .then(simple("clean", (c, s, lot) -> {
                if (!inShop(s, lot)) return "You need to be in the pizza shop.";
                s.clean(20);
                return "Cleanliness " + s.shop.cleanliness;
            }))
            .then(simple("upgrade", (c, s, lot) -> s.shop.upgradeDecoration() ? "Redecorated." : "Not possible."))
            .then(simple("job", (c, s, lot) -> s.underground.accept(s, lot)))
            .then(simple("deliver", (c, s, lot) -> s.underground.deliver(s, lot))));
    }

    private static int start(CommandContext<ServerCommandSource> c, boolean overwrite) throws CommandSyntaxException {
        ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
        SimState state = SimState.get(c.getSource().getServer());
        if (state.sim != null) return say(c, "This world already has a city.");
        if (state.unreadable != null)
            return say(c, "This world has a city save that could not be read. Nothing was changed; see latest.log.");
        if (!UnderworldMod.start(player, state, overwrite))
            return say(c, "The area around 0,0 is not bare flat grass. Use a new Superflat world, "
                + "or /uw start confirm to overwrite whatever is there.");
        return say(c, "Welcome to Underworld City. The pizza shop is in front of you.");
    }

    private static int say(CommandContext<ServerCommandSource> c, String text) {
        c.getSource().sendFeedback(() -> Text.literal(text), false);
        return 1;
    }

    private static int run(CommandContext<ServerCommandSource> c, Action action) {
        SimState state = SimState.get(c.getSource().getServer());
        if (state.sim == null) return say(c, "Run /uw start first.");
        var pos = c.getSource().getPosition();
        int lot = -1;
        for (CityPlan.Lot l : state.sim.city.lots)
            if (pos.x >= l.x() && pos.x < l.x() + CityPlan.LOT && pos.z >= l.z() && pos.z < l.z() + CityPlan.LOT + 2)
                lot = l.id();
        String result;
        try {
            result = action.run(c, state.sim, lot);
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            result = "Unknown pizza or resident.";
        }
        state.markDirty();
        return say(c, result);
    }

    private static LiteralArgumentBuilder<ServerCommandSource> simple(String name, Action a) {
        return literal(name).executes(c -> run(c, a));
    }

    private static LiteralArgumentBuilder<ServerCommandSource> withPerson(String name, Action a) {
        return literal(name).then(argument("id", IntegerArgumentType.integer(1)).executes(c -> run(c, a)));
    }

    private static int person(CommandContext<ServerCommandSource> c) {
        return IntegerArgumentType.getInteger(c, "id");
    }

    private static Types.Pizza pizza(CommandContext<ServerCommandSource> c) {
        return Types.Pizza.valueOf(StringArgumentType.getString(c, "pizza").toUpperCase(Locale.ROOT));
    }

    private static boolean inShop(Simulation s, int lot) {
        return lot == s.city.first(CityPlan.Kind.PIZZA).id();
    }
}
