package com.samajit.nettoggle;

interface IShellService {
    void destroy();
    boolean runCommand(String command);
}
