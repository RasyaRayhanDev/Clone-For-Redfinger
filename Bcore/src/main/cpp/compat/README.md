# Bionic compatibility header

`include/sys/cdefs.h` is copied from Android Bionic's public headers so the
Windows NDK r29 package can compile this native module. The NDK archive used by
this checkout does not contain that header even though its `stdint.h` includes
it. The header retains the upstream BSD-style copyright and license notice.
