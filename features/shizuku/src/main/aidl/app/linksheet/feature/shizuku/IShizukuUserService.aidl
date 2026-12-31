package app.linksheet.feature.shizuku;

import app.linksheet.feature.shizuku.ShizukuCommandResult;

interface IShizukuUserService {
    void destroy() = 16777114;
    int reset(in @nullable String packageName) = 0;
    int verify(in @nullable String packageName) = 1;
    ShizukuCommandResult runPackageCommand(in String[] args) = 2;
}
