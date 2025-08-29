package com.bfh.qualifier;

import com.bfh.qualifier.model.GenerateRequest;
import com.bfh.qualifier.model.GenerateResponse;
import com.bfh.qualifier.model.Submission;
import com.bfh.qualifier.repo.SubmissionRepo;
import com.bfh.qualifier.service.QueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.beans.factory.annotation.Value;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class StartupRunner implements CommandLineRunner {

  private final WebClient webClient;
  private final QueryService queryService;
  private final SubmissionRepo submissionRepo;

  @Value("${app.endpoints.generate}")
  private String generateUrl;

  @Value("${app.endpoints.testWebhookFallback}")
  private String fallbackWebhook;

  @Value("${app.candidate.name}")
  private String name;

  @Value("${app.candidate.regNo}")
  private String regNo;

  @Value("${app.candidate.email}")
  private String email;

  @Override
  public void run(String... args) {
    log.info("==> Starting Qualifier Flow");

    GenerateRequest body = new GenerateRequest(name, regNo, email);

    GenerateResponse resp = webClient.post()
        .uri(generateUrl)
        .bodyValue(body)
        .retrieve()
        .bodyToMono(GenerateResponse.class)
        .doOnError(e -> log.error("Generate webhook failed: {}", e.getMessage()))
        .onErrorResume(e -> Mono.just(new GenerateResponse(fallbackWebhook, "DUMMY_ACCESS_TOKEN")))
        .block();

    if (resp == null) {
      log.error("No response received from generateWebhook.");
      return;
    }

    log.info("Received webhook: {}", resp.getWebhook());
    log.info("Received accessToken: {}", mask(resp.getAccessToken()));

    String finalQuery = queryService.buildSqlForReg(regNo);

    Submission saved = submissionRepo.save(Submission.of(regNo, finalQuery));
    log.info("Stored submission id={} regNo={} ", saved.getId(), saved.getRegNo());

    try {
      var submitResp = webClient.post()
          .uri(resp.getWebhook())
          .header("Authorization", resp.getAccessToken())
          .bodyValue(new FinalQuery(finalQuery))
          .retrieve()
          .bodyToMono(String.class)
          .block();

      log.info("Webhook submission response: {}", submitResp);
    } catch (Exception e) {
      log.error("Submission failed: {}", e.getMessage());
    }

    log.info("==> Flow completed");
  }

  private String mask(String token) {
    if (token == null || token.length() < 8) return "****";
    return token.substring(0, 4) + "****" + token.substring(token.length() - 4);
  }

  record FinalQuery(String finalQuery) {}
}
