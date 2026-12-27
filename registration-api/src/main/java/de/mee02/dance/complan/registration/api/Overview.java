package de.mee02.dance.complan.registration.api;

import java.util.List;

public record Overview(EventSummary event, List<OverviewRow> rows) {
}
