package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.exception.MaxSizeException;
import com.example.travel_agent.service.ImageService;
import com.example.travel_agent.util.OssUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageServiceImpl implements ImageService {

    @Autowired
    OssUtil ossUtil;

    @Override
    public String upload(MultipartFile file) {
        try {
            return ossUtil.upload(file.getOriginalFilename(), file.getInputStream());
        } catch (Exception e) {
            e.printStackTrace();
            throw new MaxSizeException("文件上传失败: " + e.getMessage());
        }
    }
}