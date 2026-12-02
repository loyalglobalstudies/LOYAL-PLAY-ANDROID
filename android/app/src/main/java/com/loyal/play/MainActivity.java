package com.loyal.play;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        registerPlugin(LoyalTtsPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
