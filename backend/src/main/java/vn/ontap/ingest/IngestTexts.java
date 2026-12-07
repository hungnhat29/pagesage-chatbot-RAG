package vn.ontap.ingest;

import org.springframework.stereotype.Component;
import vn.ontap.common.Messages;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Chuỗi stage/thông điệp có giờ theo giờ Việt Nam (S-24-12, 14, 15). */
@Component
public class IngestTexts {
    private static final DateTimeFormatter VN = DateTimeFormatter.ofPattern("HH:mm dd/MM");

    private final EmbeddingProperties props;

    public IngestTexts(EmbeddingProperties props) { this.props = props; }

    /** Giờ Việt Nam làm tròn LÊN phút: 15:00:58 → "15:01 07/12". */
    public String vnTime(Instant t) {
        ZonedDateTime z = t.atZone(props.vnZone());
        ZonedDateTime m = z.truncatedTo(ChronoUnit.MINUTES);
        if (m.isBefore(z)) m = m.plusMinutes(1);
        return m.format(VN);
    }

    public String waiting(WaitReason reason, long seconds) {
        return String.format(reason == WaitReason.OVERLOADED ? Messages.STAGE_WAIT_OVERLOADED : Messages.STAGE_WAIT_RATE_LIMIT, seconds);
    }

    public String paused(WaitReason reason, Instant resumeAt) {
        return String.format(reason == WaitReason.OVERLOADED ? Messages.STAGE_PAUSED_OVERLOADED : Messages.STAGE_PAUSED_DAILY,
                vnTime(resumeAt));
    }

    public String slideQuota(Instant resumeAt) { return String.format(Messages.SLIDE_DAILY_QUOTA, vnTime(resumeAt)); }
}
