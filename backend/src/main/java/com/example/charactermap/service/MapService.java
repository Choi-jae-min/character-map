package com.example.charactermap.service;

import com.example.charactermap.domain.*;
import com.example.charactermap.web.Dtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class MapService {
    private final WorkRepository works;
    private final SnapshotRepository snapshots;

    public MapService(WorkRepository works, SnapshotRepository snapshots) {
        this.works = works;
        this.snapshots = snapshots;
    }

    @Transactional(readOnly = true)
    public List<WorkSummary> listWorks() {
        return works.findAllByOrderByCreatedAtAsc().stream().map(WorkSummary::of).toList();
    }

    public WorkDetail createWork(String title, String firstSnapshotName, String text) {
        Work w = new Work(title);
        w.addSnapshot(firstSnapshotName, text);
        return WorkDetail.of(works.save(w));
    }

    @Transactional(readOnly = true)
    public WorkDetail getWork(Long id) {
        return WorkDetail.of(work(id));
    }

    public WorkDetail renameWork(Long id, String title) {
        Work w = work(id);
        w.setTitle(title);
        return WorkDetail.of(w);
    }

    @Transactional(readOnly = true)
    public SnapshotDetail getSnapshot(Long id) {
        return SnapshotDetail.of(snapshot(id));
    }

    public void updateText(Long id, String text) {
        snapshot(id).setRelationsText(text == null ? "" : text);
    }

    public void savePositions(Long id, List<Position> positions) {
        Snapshot s = snapshot(id);
        for (Position p : positions) {
            s.card(p.name()).moveTo(p.x(), p.y());
        }
    }

    public void clearPositions(Long id) {
        snapshot(id).getCards().forEach(c -> c.moveTo(null, null));
    }

    private Work work(Long id) {
        return works.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "작품이 없어요: " + id));
    }

    private Snapshot snapshot(Long id) {
        return snapshots.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "시점이 없어요: " + id));
    }
}
