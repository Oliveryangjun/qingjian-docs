package com.qingjian.doc;

import com.qingjian.common.ApiResponse;
import com.qingjian.doc.vo.SearchResultVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final DocService docService;

    public SearchController(DocService docService) {
        this.docService = docService;
    }

    @GetMapping
    public ApiResponse<List<SearchResultVO>> search(@RequestParam(required = false) String searchText,
                                                   @RequestParam(required = false) Long spaceId) {
        return ApiResponse.ok(docService.search(searchText, spaceId));
    }
}