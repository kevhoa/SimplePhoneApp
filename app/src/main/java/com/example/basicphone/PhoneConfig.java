package com.example.basicphone;

/**
 * >>> EDIT THIS FILE to set up the phone. <<<
 */
final class PhoneConfig {

    private PhoneConfig() { }

    /** One big button on the home screen. */
    static final class QuickDial {
        final String label;   // text shown on the button
        final String number;  // number that gets called (leave "" to hide the button)

        QuickDial(String label, String number) {
            this.label = label;
            this.number = number;
        }
    }

    /**
     * The big call buttons on the home screen, top to bottom.
     * Add a line here and a new button appears automatically; remove a line and it disappears.
     */
    static final QuickDial[] QUICK_DIAL = {
            new QuickDial("Person 1", "+33600000001"),
            new QuickDial("Person 2", "+33600000002"),
            new QuickDial("Person 3", "+33600000003"),
    };

    /**
     * true  = the big call buttons share the whole screen height equally, so everything is
     *         visible at once (with many entries the buttons simply get smaller).
     * false = every call button has the fixed height below, and the screen scrolls
     *         down when they don't all fit.
     */
    static final boolean BUTTONS_FILL_SCREEN = true;

    /** Height of each call button in dp. Only used when BUTTONS_FILL_SCREEN = false. */
    static final int BUTTON_HEIGHT_DP = 120;

    /**
     * true  = add a "Contacts" button as the last big button (same look, smaller text).
     * false = no Contacts button.
     */
    static final boolean SHOW_CONTACTS_BUTTON = false;

    /**
     * Height of the Contacts button, in dp (about 64 = slim, 100 = tall).
     * 0 = same size as the other big buttons (they share the screen equally).
     */
    static final int CONTACTS_BUTTON_HEIGHT_DP = 64;

    /** Text size of the Contacts button, in sp. */
    static final float CONTACTS_TEXT_SP = 20f;
}
