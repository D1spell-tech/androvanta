// Adapted from the Shizuku shell-service AIDL contract in cyb3rl00m/prune-debloater (GPL-3.0).
// Modified for AndroVanta on 2026-12-28; see docs/INSPIRATION.md and licenses/PRUNE-GPL-3.0.txt.

package com.d1spell.androvanta;

import android.os.Bundle;

interface IShellService {
    void destroy() = 16777114;
    Bundle exec(in String[] argv, long timeoutMillis) = 1;
    int uid() = 2;
}
