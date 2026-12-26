package com.aperture.domain;

import java.time.Instant;
import java.util.List;

/** RFC 4180-style UTF-8 CSV. Text cells are protected from spreadsheet formula interpretation. */
public final class ExecutionCsv {
    private ExecutionCsv(){}
    public static String encode(List<ExecutionReport.Fill> fills){
        if(fills.size()>ExecutionFilter.MAX_MATCHES)throw new IllegalArgumentException("CSV supports up to 25000 matching fills");
        var out=new StringBuilder("sequence,request_id,symbol,side,quantity,price_cents,notional_cents,realized_pnl_cents,executed_at_utc\r\n");
        for(var f:fills){
            out.append(f.seq()).append(',').append(text(f.id())).append(',').append(text(f.symbol())).append(',')
                .append(text(f.side().name())).append(',').append(f.quantity()).append(',').append(f.price()).append(',')
                .append(f.notional()).append(',').append(f.realized()).append(',').append(text(Instant.ofEpochMilli(f.time()).toString())).append("\r\n");
        }
        return out.toString();
    }
    static String text(String value){
        // Leading formula markers (including after whitespace) and control prefixes are escaped with an apostrophe.
        String trimmed=value.stripLeading();
        if(!trimmed.isEmpty()&&"=+-@".indexOf(trimmed.charAt(0))>=0 || value.startsWith("\t")||value.startsWith("\r")||value.startsWith("\n"))
            value="'"+value;
        return "\""+value.replace("\"","\"\"")+"\"";
    }
}
