package com.samajit.nettoggle;

interface IShellService {
    // Reserved transaction code used by Shizuku to destroy the user service.
    void destroy() = 16777114;

    // Application-defined methods must have explicit IDs when one method uses an ID.
    boolean runCommand(String command) = 1;
}
