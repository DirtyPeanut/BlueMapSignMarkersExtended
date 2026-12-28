package com.tpwalke2.bluemapsignmarkers.core.signs;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;

public final class SignHelper {
    private SignHelper() {}

    // SignManager parses both raw sides together under its runtime config lock.
    public static SignEntry createSignEntry(Sign sign, String playerId) {
        var front = sign.getSide(Side.FRONT);
        var back = sign.getSide(Side.BACK);
        var key = new SignEntryKey(sign.getX(), sign.getY(), sign.getZ(), sign.getWorld().getKey().toString());
        return capture(key, playerId, front, back);
    }

    static SignEntry capture(SignEntryKey key, String playerId, SignSide front, SignSide back) {
        return new SignEntry(key, playerId, null, null, System.currentTimeMillis(),
                lines(front), lines(back), dye(front), dye(back));
    }

    private static String[] lines(SignSide side) {
        return side.lines().stream().map(PlainTextComponentSerializer.plainText()::serialize).toArray(String[]::new);
    }

    private static String dye(SignSide side) {
        var color = side.getColor();
        return color == null ? SignEntryHelper.UNDYED_DYE : color.name();
    }
}
