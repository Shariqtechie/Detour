package fe.linksheet.module.update

/** Beta releases are only considered while automatic checks are enabled. */
fun effectiveBeta(autoCheckOn: Boolean, betaPref: Boolean): Boolean {
    return autoCheckOn && betaPref
}
