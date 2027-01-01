package org.ieeehongik.backend.study.controller;

import org.ieeehongik.backend.global.response.ApiResponse;
import org.ieeehongik.backend.study.dto.StudyRecruitmentResponse;
import org.ieeehongik.backend.study.service.StudyRecruitmentQueryService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/studies/recruitments")
public class StudyRecruitmentController {
  private final StudyRecruitmentQueryService service;

  public StudyRecruitmentController(StudyRecruitmentQueryService service) {
    this.service = service;
  }

  @GetMapping
  public ApiResponse<StudyRecruitmentResponse.Page> list(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
    return ApiResponse.success(service.list(page, size));
  }

  @GetMapping("/{id}")
  public ApiResponse<StudyRecruitmentResponse.Detail> detail(@PathVariable long id) {
    return ApiResponse.success(service.detail(id));
  }
}
