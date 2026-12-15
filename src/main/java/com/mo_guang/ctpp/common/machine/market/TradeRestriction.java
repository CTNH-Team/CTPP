package com.mo_guang.ctpp.common.machine.market;

import org.jetbrains.annotations.Nullable;

/**
 * Which side of a trade the ticket allows. Every line trades in exactly one direction: a line that could do both
 * would buy back what it just sold and cycle forever in the same machine.
 * <p>
 * The NBT names are the ones the ticket format documents ({@code "buy_only"} / {@code "sell_only"}), so they must
 * not be renamed casually: existing tickets in the world carry these strings.
 */
public enum TradeRestriction {

    /** The machine buys from the player: goods go in, money comes out. */
    BUY_ONLY("buy_only"),
    /** The machine sells to the player: money goes in, goods come out. */
    SELL_ONLY("sell_only");

    private final String tagName;

    TradeRestriction(String tagName) {
        this.tagName = tagName;
    }

    public String getTagName() {
        return tagName;
    }

    public boolean allowsBuy() {
        return this == BUY_ONLY;
    }

    public boolean allowsSell() {
        return this == SELL_ONLY;
    }

    /**
     * @return the restriction named {@code name}, or {@link #SELL_ONLY} for an absent or unknown name
     */
    public static TradeRestriction fromTagName(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            // Legacy tickets written in the former both-directions mode carry no restriction tag; they sold first,
            // so read them as sell-only instead of changing what an existing shop does.
            return SELL_ONLY;
        }
        for (TradeRestriction restriction : values()) {
            if (name.equals(restriction.tagName)) {
                return restriction;
            }
        }
        return SELL_ONLY;
    }
}
