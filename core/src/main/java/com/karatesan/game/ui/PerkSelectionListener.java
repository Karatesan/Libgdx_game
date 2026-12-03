package com.karatesan.game.ui;

import com.karatesan.game.data.perk.PerkOffer;

public interface PerkSelectionListener {
    void perkSelectionCallback(PerkOffer offer);
    void perkSkipCallback();
}
