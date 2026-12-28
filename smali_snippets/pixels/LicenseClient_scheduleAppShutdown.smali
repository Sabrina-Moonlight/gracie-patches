# com/pairip/licensecheck/LicenseClient.smali
# Blocks delayed System.exit (0x7530 ms) after license fail.

.method private scheduleAppShutdown()V
    .locals 0
    return-void
.end method
