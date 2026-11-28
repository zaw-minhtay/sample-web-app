package com.example.webapp;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.jayway.jsonpath.JsonPath;

import software.amazon.awssdk.core.exception.SdkClientException;

/** Tests the HTTP API against an in-memory store (no DynamoDB). */
class ItemControllerTest {

    private InMemoryItemStore store;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        store = new InMemoryItemStore();
        var controller = new ItemController(store, "1.2.0", "1a2b3c4");
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiErrors()).build();
    }

    private String createItem(String json) throws Exception {
        String body = mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void healthCheckReturnsOk() throws Exception {
        mvc.perform(get("/healthz")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @Test
    void infoShowsNameVersionAndCommit() throws Exception {
        mvc.perform(get("/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app").value("sample-web-app"))
                .andExpect(jsonPath("$.version").value("1.2.0"))
                .andExpect(jsonPath("$.commit").value("1a2b3c4"));
    }

    @Test
    void createdItemCanBeRetrieved() throws Exception {
        String id = createItem("{\"name\": \"Book\", \"description\": \"Read later\"}");

        mvc.perform(get("/items/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Book"))
                .andExpect(jsonPath("$.description").value("Read later"));
    }

    @Test
    void listReturnsItemsInCreationOrder() throws Exception {
        createItem("{\"name\": \"Book\"}");
        createItem("{\"name\": \"Pen\"}");

        mvc.perform(get("/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Book"))
                .andExpect(jsonPath("$[1].name").value("Pen"))
                .andExpect(jsonPath("$[1].description").value(""));
    }

    @Test
    void updateChangesTheItem() throws Exception {
        String id = createItem("{\"name\": \"Book\", \"description\": \"Read later\"}");

        mvc.perform(put("/items/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Book\", \"description\": \"Finished\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Finished"));

        mvc.perform(get("/items/" + id)).andExpect(jsonPath("$.description").value("Finished"));
    }

    @Test
    void missingItemReturns404() throws Exception {
        mvc.perform(get("/items/no-such-id"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("item not found"));
        mvc.perform(put("/items/no-such-id").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"X\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidBodyReturns400() throws Exception {
        mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON).content("{\"description\": \"no name\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("name is required (1-100 characters)"));
        mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void storageErrorReturns503() throws Exception {
        store.failWith(SdkClientException.create("DynamoDB unreachable"));

        mvc.perform(get("/items"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("storage unavailable, try again"));
    }
}
