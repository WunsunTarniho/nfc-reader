package com.wunsun.plugins.nfcreader;

import com.getcapacitor.Logger;

public class NFCReader {

    public String echo(String value) {
        Logger.info("Echo", value);
        return value;
    }
}
