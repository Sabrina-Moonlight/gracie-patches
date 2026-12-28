# com/pairip/licensecheck/LicenseClient.smali
# Called from com.pairip.application.Application.attachBaseContext — must no-op
# or sideload fails and scheduleAppShutdown kills the process.

.method public static checkLicense(Landroid/content/Context;)V
    .locals 0
    return-void
.end method
