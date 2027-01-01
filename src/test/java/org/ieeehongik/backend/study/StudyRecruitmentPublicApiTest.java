package org.ieeehongik.backend.study;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
import java.time.Instant;
import org.ieeehongik.backend.study.domain.StudyRecruitment;
import org.ieeehongik.backend.study.repository.StudyRecruitmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudyRecruitmentPublicApiTest {
  private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");
  private static final String PATH = "/api/v1/studies/recruitments";
  @Autowired private MockMvc mvc;
  @Autowired private StudyRecruitmentRepository repository;

  @MockitoBean(name = "studyClock")
  private Clock clock;

  @BeforeEach
  void fixTime() {
    when(clock.instant()).thenReturn(NOW);
  }

  @Test
  void anonymousListExcludesDraftCancelledAndFuturePublications() throws Exception {
    var published = save("공개 모집", NOW.minusSeconds(10), NOW.plusSeconds(10), NOW);
    repository.saveAndFlush(new StudyRecruitment("비공개", "내부 메모", NOW, NOW.plusSeconds(10)));
    var cancelled = save("취소", NOW, NOW.plusSeconds(10), NOW);
    cancelled.cancel();
    repository.saveAndFlush(cancelled);
    save("공개 예정", NOW, NOW.plusSeconds(10), NOW.plusSeconds(1));
    mvc.perform(get(PATH))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.totalElements").value(1))
        .andExpect(jsonPath("$.data.items[0].id").value(published.getId().intValue()))
        .andExpect(jsonPath("$.data.items[0].applicationStatus").value("OPEN"))
        .andExpect(jsonPath("$.data.items[0].description").doesNotExist())
        .andExpect(jsonPath("$.data.items[0].version").doesNotExist());
  }

  @Test
  void paginationUsesPublicationThenIdDescendingWithCorrectTotals() throws Exception {
    save("older", NOW, NOW.plusSeconds(10), NOW.minusSeconds(1));
    var first = save("first", NOW, NOW.plusSeconds(10), NOW);
    var second = save("second", NOW, NOW.plusSeconds(10), NOW);
    mvc.perform(get(PATH).param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalElements").value(3))
        .andExpect(jsonPath("$.data.totalPages").value(3))
        .andExpect(jsonPath("$.data.items[0].id").value(second.getId().intValue()));
    mvc.perform(get(PATH).param("page", "1").param("size", "1"))
        .andExpect(jsonPath("$.data.items[0].id").value(first.getId().intValue()));
    mvc.perform(get(PATH).param("page", "3").param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items").isEmpty())
        .andExpect(jsonPath("$.data.totalElements").value(3));
  }

  @Test
  void emptyListReturnsAnEmptyPage() throws Exception {
    mvc.perform(get(PATH))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items").isEmpty())
        .andExpect(jsonPath("$.data.totalElements").value(0));
  }

  @Test
  void detailUsesHalfOpenApplicationWindowAndKeepsClosedRecruitmentsVisible() throws Exception {
    var upcoming = save("예정", NOW.plusSeconds(1), NOW.plusSeconds(10), NOW);
    var open = save("시작 경계", NOW, NOW.plusSeconds(10), NOW);
    var closed = save("마감 경계", NOW.minusSeconds(10), NOW, NOW.minusSeconds(20));
    for (var pair : new Object[][] {{upcoming, "UPCOMING"}, {open, "OPEN"}, {closed, "CLOSED"}}) {
      var item = (StudyRecruitment) pair[0];
      mvc.perform(get(PATH + "/" + item.getId()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.description").value("모집 안내"))
          .andExpect(jsonPath("$.data.applicationStatus").value(pair[1]))
          .andExpect(jsonPath("$.data.createdAt").doesNotExist())
          .andExpect(jsonPath("$.data.status").doesNotExist());
    }
  }

  @Test
  void unpublishedCancelledAndMissingDetailsAreIndistinguishable() throws Exception {
    var draft = repository.saveAndFlush(new StudyRecruitment("초안", "비밀", NOW, NOW.plusSeconds(10)));
    var future = save("예정", NOW, NOW.plusSeconds(10), NOW.plusSeconds(1));
    var cancelled = save("취소", NOW, NOW.plusSeconds(10), NOW);
    cancelled.cancel();
    repository.saveAndFlush(cancelled);
    for (long id : new long[] {draft.getId(), future.getId(), cancelled.getId(), Long.MAX_VALUE}) {
      mvc.perform(get(PATH + "/" + id))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("STUDY_RECRUITMENT_NOT_FOUND"))
          .andExpect(jsonPath("$.data").isEmpty());
    }
  }

  @Test
  void rejectsInvalidPageSizeAndIdentifiers() throws Exception {
    for (var pair :
        new String[][] {
          {"page", "-1"},
          {"size", "0"},
          {"size", "101"},
          {"page", "2147483647"},
          {"page", "2147483648"},
          {"size", "abc"}
        }) {
      mvc.perform(get(PATH).param(pair[0], pair[1]))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false));
    }
    mvc.perform(get(PATH + "/0")).andExpect(status().isBadRequest());
    mvc.perform(get(PATH + "/abc")).andExpect(status().isBadRequest());
  }

  @Test
  void rejectsInvalidModelWithoutPersisting() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new StudyRecruitment(" ", "", NOW, NOW.plusSeconds(1)));
    assertThrows(
        IllegalArgumentException.class,
        () -> new StudyRecruitment("x".repeat(201), "", NOW, NOW.plusSeconds(1)));
    assertThrows(IllegalArgumentException.class, () -> new StudyRecruitment("모집", "", NOW, NOW));
    assertThrows(
        IllegalArgumentException.class,
        () -> new StudyRecruitment("모집", "", NOW, NOW.minusSeconds(1)));
    assertEquals(0, repository.count());
  }

  private StudyRecruitment save(String title, Instant start, Instant end, Instant publication) {
    var item = new StudyRecruitment(title, "모집 안내", start, end);
    item.publish(publication);
    return repository.saveAndFlush(item);
  }
}
