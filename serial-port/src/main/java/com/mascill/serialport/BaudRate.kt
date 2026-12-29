package com.mascill.serialport

/**
 * Serial speeds accepted by the native port opener.
 *
 * @property bps speed in bits per second
 */
enum class BaudRate(val bps: Int) {
    /** 50 bps. */
    B50(50),

    /** 75 bps. */
    B75(75),

    /** 110 bps. */
    B110(110),

    /** 134 bps. */
    B134(134),

    /** 150 bps. */
    B150(150),

    /** 200 bps. */
    B200(200),

    /** 300 bps. */
    B300(300),

    /** 600 bps. */
    B600(600),

    /** 1200 bps. */
    B1200(1200),

    /** 1800 bps. */
    B1800(1800),

    /** 2400 bps. */
    B2400(2400),

    /** 4800 bps. */
    B4800(4800),

    /** 9600 bps. */
    B9600(9600),

    /** 19200 bps. */
    B19200(19200),

    /** 38400 bps. */
    B38400(38400),

    /** 57600 bps. */
    B57600(57600),

    /** 115200 bps. */
    B115200(115200),

    /** 230400 bps. */
    B230400(230400),

    /** 460800 bps. */
    B460800(460800),

    /** 500000 bps. */
    B500000(500000),

    /** 576000 bps. */
    B576000(576000),

    /** 921600 bps. */
    B921600(921600),

    /** 1000000 bps. */
    B1000000(1_000_000),

    /** 1152000 bps. */
    B1152000(1_152_000),

    /** 1500000 bps. */
    B1500000(1_500_000),

    /** 2000000 bps. */
    B2000000(2_000_000),

    /** 2500000 bps. */
    B2500000(2_500_000),

    /** 3000000 bps. */
    B3000000(3_000_000),

    /** 3500000 bps. */
    B3500000(3_500_000),

    /** 4000000 bps. */
    B4000000(4_000_000),
    ;

    /** Lookup helpers for apps that store a baud rate as an integer. */
    companion object {
        /**
         * Returns the [BaudRate] whose [bps] equals [bps], or `null` if unsupported.
         *
         * @param bps speed in bits per second
         * @return matching rate, or `null`
         */
        fun fromBps(bps: Int): BaudRate? = entries.firstOrNull { it.bps == bps }
    }
}
