package vn.edu.utc.rag;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.edu.utc.rag.controller.ingestion.DocumentsController;
import vn.edu.utc.rag.dto.request.common.PublicationRequest;
import vn.edu.utc.rag.dto.request.editorial.EditorialDraftRequest;
import vn.edu.utc.rag.service.ingestion.DocumentService;
import vn.edu.utc.rag.service.ingestion.ProgramService;
import vn.edu.utc.rag.configuration.validation.Input;

class RequestDtoTest {
  private final ObjectMapper json = new ObjectMapper();

  @Test
  void publicationPreservesMissingNullAndUnknownFieldsForValidation() throws Exception {
    assertThat(json.readValue("{}", PublicationRequest.class).toMap()).isEmpty();
    assertThat(json.readValue("{\"version_id\":null}", PublicationRequest.class).toMap())
        .containsEntry("version_id", null);
    var request =
        json.readValue("{\"version_id\":\"12\",\"unexpected\":true}", PublicationRequest.class);
    assertThat(request.toMap()).containsEntry("version_id", "12");
    assertThatThrownBy(() -> Input.only(request.toMap(), "version_id"))
        .isInstanceOf(vn.edu.utc.rag.exception.ApiException.class);
  }

  @Test
  void editorialDraftPreservesNestedInputsAndDecimalStrings() throws Exception {
    String body =
        """
        {"source_revision_id":"12","inputs":[{"input_code":"math",
        "bands":[{"lower_bound":"1.25","converted_value":"2.50"}]}],
        "formula_config":{"weights":{"math":"2"}}}
        """;
    var request = json.readValue(body, EditorialDraftRequest.class);
    assertThat(request.toMap()).isEqualTo(json.readValue(body, Map.class));
  }

  @Test
  void multipartDtoBindsWireNamesAndRequiresFile() throws Exception {
    var documents = mock(DocumentService.class);
    var programs = mock(ProgramService.class);
    var mvc = MockMvcBuilders.standaloneSetup(new DocumentsController(programs, documents)).build();
    var file = new MockMultipartFile("file", "guide.pdf", "application/pdf", new byte[] {1});
    when(documents.upload(
            any(), eq("Guide"), eq("https://utc.edu.vn/guide"), eq("HN"), eq(2026), any()))
        .thenReturn(Map.of("id", "12"));

    mvc.perform(
            multipart("/api/v1/editorial/document-revisions")
                .file(file)
                .param("title", "Guide")
                .param("official_url", "https://utc.edu.vn/guide")
                .param("campus_code", "HN")
                .param("year", "2026"))
        .andExpect(status().isAccepted())
        .andExpect(header().string("Location", "/api/v1/editorial/document-revisions/12"));
    verify(documents)
        .upload(any(), eq("Guide"), eq("https://utc.edu.vn/guide"), eq("HN"), eq(2026), any());

    mvc.perform(
            multipart("/api/v1/editorial/document-revisions")
                .param("title", "Guide")
                .param("official_url", "https://utc.edu.vn/guide"))
        .andExpect(status().isBadRequest());
    verifyNoMoreInteractions(documents);
  }
}
