package org.conscrypt;

import java.security.Provider;

public final class Conscrypt {
    private Conscrypt() {}
    public static Provider newProvider() {
        return java.security.Security.getProviders()[0];
    }
}
