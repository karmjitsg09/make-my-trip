package com.makemytrip.demo;

import com.makemytrip.demo.models.Hotel;
import com.makemytrip.demo.models.RecommendationFeedback;
import com.makemytrip.demo.models.BookingType;
import com.makemytrip.demo.models.SavedItem;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.HotelRepositary;
import com.makemytrip.demo.repositaries.RecommendationFeedbackRepositary;
import com.makemytrip.demo.repositaries.ReviewAtomicRepositary;
import com.makemytrip.demo.repositaries.SavedItemRepositary;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.repositaries.VisitRepositary;
import com.makemytrip.demo.services.JwtService;
import com.makemytrip.demo.services.Recommender.Visit;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecommendationTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private MongoClient mongoClient;
    @MockitoBean
    private UserRepositary userRepositary;
    @MockitoBean
    private HotelRepositary hotelRepositary;
    @MockitoBean
    private ReviewAtomicRepositary reviewAtomic;
    @MockitoBean
    private VisitRepositary visits;
    @MockitoBean
    private RecommendationFeedbackRepositary feedback;
    @MockitoBean
    private SavedItemRepositary savedItems;

    @BeforeEach
    void setUp() {
        List<Hotel> hotels = List.of(hotel("g1", "Goa"), hotel("c1", "Chennai"), hotel("d1", "Delhi"));
        when(hotelRepositary.findByActiveTrue()).thenReturn(hotels);
        hotels.forEach(h -> when(hotelRepositary.findById(h.getId())).thenReturn(Optional.of(h)));
        when(visits.of("u1")).thenReturn(List.of(new Visit("u1", "Goa", "g1", 5)));
        when(visits.homeAirport("u1")).thenReturn("BLR");
    }

    @Test
    void suggestionsComeWithAReason() throws Exception {
        mockMvc.perform(get("/recommendations")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/recommendations").header("Authorization", token())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].city").value("Chennai"))
                .andExpect(jsonPath("$[0].headline").value("You liked beaches! Try Chennai."))
                .andExpect(jsonPath("$[0].why").isNotEmpty())
                .andExpect(jsonPath("$[?(@.city == 'Goa')]").isEmpty())
                .andExpect(jsonPath("$[?(@.type == 'DESTINATION' && @.city == 'Chennai')].toCode").value("MAA"))
                .andExpect(jsonPath("$[?(@.type == 'DESTINATION' && @.city == 'Chennai')].fromCode").value("BLR"));
    }

    @Test
    void savedHotelsChangeTheSuggestions() throws Exception {
        when(visits.of("u1")).thenReturn(List.of());
        SavedItem item = new SavedItem();
        item.setType(BookingType.HOTEL);
        item.setTargetId("g1");
        item.setTitle("Goa Hotel");
        item.setCity("Goa");
        when(savedItems.findByUserIdOrderBySavedAtDesc("u1")).thenReturn(List.of(item));
        mockMvc.perform(get("/recommendations").header("Authorization", token())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].headline").value("Because you saved Goa Hotel in Goa."))
                .andExpect(jsonPath("$[?(@.id == 'g1')]").isEmpty());
    }

    @Test
    void feedbackIsSavedOnceForEachSuggestion() throws Exception {
        send("{\"type\":\"HOTEL\",\"id\":\"d1\",\"helpful\":false}").andExpect(status().isNoContent());
        ArgumentCaptor<RecommendationFeedback> saved = ArgumentCaptor.forClass(RecommendationFeedback.class);
        verify(feedback).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo("u1|HOTEL|d1");
        assertThat(saved.getValue().getCity()).isEqualTo("Delhi");
        assertThat(saved.getValue().isHelpful()).isFalse();

        when(feedback.findByUserId("u1")).thenReturn(List.of(saved.getValue()));
        mockMvc.perform(get("/recommendations").header("Authorization", token()))
                .andExpect(jsonPath("$[?(@.id == 'd1')]").isEmpty());
        send("{\"type\":\"DESTINATION\",\"id\":\"Manali\",\"helpful\":true}").andExpect(status().isNoContent());
    }

    @Test
    void wrongFeedbackIsRefused() throws Exception {
        send("{\"type\":\"HOTEL\",\"id\":\"none\",\"helpful\":true}").andExpect(status().isNotFound());
        send("{\"type\":\"DESTINATION\",\"id\":\"Atlantis\",\"helpful\":true}").andExpect(status().isNotFound());
        send("{\"type\":\"CAR\",\"id\":\"x\",\"helpful\":true}").andExpect(status().isBadRequest());
        send("{\"type\":\"HOTEL\",\"id\":\"d1\"}").andExpect(status().isBadRequest());
    }

    @Test
    void hiddenSuggestionsCanComeBack() throws Exception {
        mockMvc.perform(delete("/recommendations/feedback").header("Authorization", token())).andExpect(status().isNoContent());
        verify(feedback).deleteByUserIdAndHelpfulFalse("u1");
    }

    private ResultActions send(String body) throws Exception {
        return mockMvc.perform(post("/recommendations/feedback").header("Authorization", token())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Hotel hotel(String id, String city) {
        Hotel hotel = new Hotel();
        hotel.setId(id);
        hotel.setName(city + " Hotel");
        hotel.setCity(city);
        hotel.setImages(List.of("/x.svg"));
        return hotel;
    }

    private String token() {
        return "Bearer " + jwtService.generateToken(new Users("u1", "Asha", "Patel", "a@example.com", "x", "USER", null));
    }
}
