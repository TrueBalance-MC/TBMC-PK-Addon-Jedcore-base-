package com.jedk1.jedcore.policies.removal;

import com.projectkorra.projectkorra.GeneralMethods;
import org.bukkit.entity.Player;

public class IsDeadRemovalPolicy implements RemovalPolicy {
    private Player player;

    public IsDeadRemovalPolicy(Player player) {
        this.player = player;
    }

    @Override
    public boolean shouldRemove() {
        return this.player == null || !GeneralMethods.isOnline(this.player) || this.player.isDead();
    }

    @Override
    public String getName() {
        return "IsDead";
    }
}
