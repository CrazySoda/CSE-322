package protocol;

import java.util.List;

public class HistoryList implements Packet {
    public List<String> records;

    public HistoryList() {}
    public HistoryList(List<String> records) {
        this.records = records;
    }
}
