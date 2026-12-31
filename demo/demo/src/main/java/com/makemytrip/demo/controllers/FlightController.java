package com.makemytrip.demo.controllers;

import com.makemytrip.demo.dto.FareDay;
import com.makemytrip.demo.dto.FlightResponse;
import com.makemytrip.demo.dto.FlightSearchRequest;
import com.makemytrip.demo.dto.FlightStatusResponse;
import com.makemytrip.demo.dto.PageResponse;
import com.makemytrip.demo.dto.PriceHistoryResponse;
import com.makemytrip.demo.dto.SeatMapResponse;
import com.makemytrip.demo.models.CabinType;
import com.makemytrip.demo.services.FlightServices;
import com.makemytrip.demo.services.FlightStatusServices;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

// Open to everyone, including visitors who are not logged in.
@RestController
@RequestMapping("/flights")
public class FlightController {

    private final FlightServices flightServices;
    private final FlightStatusServices flightStatusServices;

    public FlightController(FlightServices flightServices, FlightStatusServices flightStatusServices) {
        this.flightServices = flightServices;
        this.flightStatusServices = flightStatusServices;
    }

    @GetMapping
    public PageResponse<FlightResponse> search(@Valid @ModelAttribute FlightSearchRequest request) {
        return flightServices.search(request);
    }

    // The cheapest price of each day around the chosen date
    @GetMapping("/fare-calendar")
    public List<FareDay> fareCalendar(@Valid @ModelAttribute FlightSearchRequest request) {
        return flightServices.fareCalendar(request);
    }

    @GetMapping("/live")
    public List<FlightStatusResponse> live(@RequestParam(defaultValue = "") String number) {
        String start = number.trim().toUpperCase(Locale.ROOT);
        if (!start.matches("[A-Z0-9]{0,10}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use only letters and numbers, for example NLG101");
        }
        return flightStatusServices.board(start);
    }

    @GetMapping("/{id}/status")
    public FlightStatusResponse status(@PathVariable String id) {
        return flightStatusServices.status(id);
    }

    @GetMapping("/{id}")
    public FlightResponse get(@PathVariable String id) {
        return flightServices.getPublic(id);
    }

    @GetMapping("/{id}/seats")
    public SeatMapResponse seats(@PathVariable String id) {
        return flightServices.seatMap(id);
    }

    @GetMapping("/{id}/price-history")
    public PriceHistoryResponse priceHistory(@PathVariable String id, @RequestParam CabinType cabin) {
        return flightServices.priceHistory(id, cabin);
    }
}
