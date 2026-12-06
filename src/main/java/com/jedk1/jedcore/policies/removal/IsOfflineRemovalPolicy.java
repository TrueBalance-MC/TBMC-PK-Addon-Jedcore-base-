package com.jedk1.jedcore.policies.removal;

import com.projectkorra.projectkorra.GeneralMethods;
import org.bukkit.entity.Player;

public class IsOfflineRemovalPolicy implements RemovalPolicy {
    private Player player;

    public IsOfflineRemovalPolicy(Player player) {
        this.player = player;
    }

    @Override
    public boolean shouldRemove() {
        return this.player == null || !GeneralMethods.isOnline(this.player);
    }

    @Override
    public String getName() {
        return "IsOffline";
    }
}
