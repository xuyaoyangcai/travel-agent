package com.example.travel_agent.controller;

import com.example.travel_agent.service.ImageService;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/tools")
public class ToolsController {

    @Autowired
    ImageService imageService;

    @PostMapping("/images")
    public Response<String> upload(@RequestParam MultipartFile file) {
        return Response.buildSuccess(imageService.upload(file));
    }
}