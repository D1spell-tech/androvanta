// Portions adapted from cyb3rl00m/prune-debloater (GPL-3.0).
// AndroVanta modifications Copyright (C) 2026 D1spell-tech.
// SPDX-License-Identifier: GPL-3.0-only
// Source history and attribution: THIRD_PARTY_NOTICES.md. Full terms: LICENSE.

package com.d1spell.androvanta;

import android.os.Bundle;

interface IShellService {
    void destroy() = 16777114;
    Bundle exec(in String[] argv, long timeoutMillis) = 1;
    int uid() = 2;
}
