package com.d1spell.androvanta;

import android.os.Bundle;

interface IShellService {
    void destroy() = 16777114;
    Bundle exec(in String[] argv, long timeoutMillis) = 1;
    int uid() = 2;
}
