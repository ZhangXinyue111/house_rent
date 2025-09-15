package com.javaclimb.houserent.controller.front;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.javaclimb.houserent.common.base.BaseController;
import com.javaclimb.houserent.common.constant.Constant;
import com.javaclimb.houserent.common.enums.HouseRentTypeEnum;
import com.javaclimb.houserent.entity.House;
import com.javaclimb.houserent.entity.User;
import com.javaclimb.houserent.entity.ViewRecord;
import com.javaclimb.houserent.mapper.HouseMapper;
import com.javaclimb.houserent.mapper.UserMapper;
import com.javaclimb.houserent.mapper.ViewRecordMapper;
import com.javaclimb.houserent.service.HouseService;
import com.javaclimb.houserent.service.OrderService;
import com.javaclimb.houserent.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 前端首页控制器
 */
@Controller
public class IndexController extends BaseController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private HouseService houseService;

    @Autowired
    private UserService userService;
    @Resource
    private UserMapper userMapper;
    @Resource
    private HouseMapper houseMapper;
    @Resource
    private ViewRecordMapper viewRecordMapper;

    /**
     * 前端首页
     */
    @RequestMapping("/")
    public String index(Model model, HttpSession session){
        // 猜你喜欢
        Object obj = session.getAttribute(Constant.SESSION_USER_KEY);
        if (obj != null) {
            User user = (User) obj;
            List<User> userList = userMapper.selectList(new QueryWrapper<>());
            QueryWrapper<House> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 0);
            List<House> houseList = houseMapper.selectList(queryWrapper);
            List<ViewRecord> viewRecordList = viewRecordMapper.selectList(new QueryWrapper<>());
            List<Long> recommendIdList = userRecommend(String.valueOf(user.getId()), userList, houseList, viewRecordList);
            List<House> recommendList = new ArrayList<>();
            for (Long id : recommendIdList) {
                House house = houseMapper.selectById(id);
                recommendList.add(house);
                model.addAttribute("recommendList", recommendList);
            }
        }
        //最新整租
        model.addAttribute("rencentWholeHouseList",houseService.findTopList(HouseRentTypeEnum.WHOLE.getValue(), Constant.INDEX_HOUSE_NUM));
        //最新合租
        model.addAttribute("rencentShareHouseList",houseService.findTopList(HouseRentTypeEnum.SHARE.getValue(), Constant.INDEX_HOUSE_NUM));
        return "front/index";

    }

    private List<Long> userRecommend(String userId, List<User> userList, List<House> itemList, List<ViewRecord> viewRecordList) {
        // 构建二维数据存储用户对物品的分数，浏览一次算一分，最高算10分
        double[][] scoreArr = new double[userList.size()][itemList.size()];
        List<ScoreDto> scoreDtoList = new ArrayList<>();
        for (ViewRecord viewRecord : viewRecordList) {
            double score = 10d;
            if (viewRecord.getNum() < score) {
                score = viewRecord.getNum();
            }
            ScoreDto scoreDto = new ScoreDto(String.valueOf(viewRecord.getUserId()), String.valueOf(viewRecord.getHouseId()), score);
            scoreDtoList.add(scoreDto);
        }

        for (ScoreDto scoreDto : scoreDtoList) {
            String currentUserId = scoreDto.getUserId();
            String currentItemId = scoreDto.getItemId();
            for (int i = 0; i < userList.size(); i++) {
                User user = userList.get(i);
                if (currentUserId.equals(String.valueOf(user.getId()))) {
                    for (int j = 0; j < itemList.size(); j++) {
                        House item = itemList.get(j);
                        if (currentItemId.equals(String.valueOf(item.getId()))) {
                            scoreArr[i][j] = scoreDto.getScore();
                            break;
                        }
                    }
                    break;
                }
            }
        }
        System.out.println("打印评分矩阵：");
        for (int i = 0; i < scoreArr.length; i++) {
            for (int j = 0; j < scoreArr[i].length; j++) {
                System.out.print(String.format("%.2f", scoreArr[i][j]) + "\t");
            }
            System.out.println();
        }
        // 根据评分矩阵构建相似度矩阵，基于用户协同，所以二维数组的长和宽都是用户数
        double[][] similarScoreArr = new double[userList.size()][userList.size()];
        for (int i = 0; i < userList.size(); i++) {
            for (int j = i; j < userList.size(); j++) {
                if (i == j) {
                    similarScoreArr[i][j] = 1;
                } else {
                    // 应用余弦相似度计算
                    double[] arr1 = scoreArr[i];
                    double[] arr2 = scoreArr[j];
                    double molecule =0;
                    double denominator1 = 0;
                    double denominator2 = 0;
                    for (int k = 0; k < arr1.length; k++) {
                        denominator1 += Math.pow(arr1[k], 2);
                        denominator2 += Math.pow(arr2[k], 2);
                        molecule += arr1[k] * arr2[k];
                    }
                    // 分母
                    double denominator = Math.sqrt(denominator1) * Math.sqrt(denominator2);
                    if (denominator != 0) {
                        double resultScore = molecule / denominator;
                        similarScoreArr[i][j] = resultScore;
                        similarScoreArr[j][i] = resultScore;
                    }
                }
            }
        }
        System.out.println("打印相似度矩阵：");
        for (int i = 0; i < similarScoreArr.length; i++) {
            for (int j = 0; j < similarScoreArr[i].length; j++) {
                System.out.print(String.format("%.2f", similarScoreArr[i][j]) + "\t");
            }
            System.out.println();
        }
        /*
            接下来就是 相似度矩阵 * 评分矩阵 = 推荐矩阵，
            这个思路就是一个用户对项目的评分是来源于其他那个写与他相似的用户对项目的评分
            相似度越高，分数的影响则越大，这个时候回顾一下以前学的矩阵相乘，就是前一个矩阵的每一行 * 后一个矩阵的每一列
        */
        // 定义推荐矩阵
        double[][] recommendScoreArr = new double[userList.size()][itemList.size()];
        /*
            由于前一个矩阵每一行 * 后一个矩阵每一列算起来比较麻烦，所以把后一个矩阵进行倒置一下，行变列，列变行，
            这样就变成前一个矩阵的每一行 * 后一个矩阵的每一行，比较容易计算和理解
         */
        double[][] invertScoreArr = new double[itemList.size()][userList.size()];
        for (int i = 0; i < scoreArr.length; i++) {
            for (int j = 0; j < scoreArr[i].length; j++) {
                invertScoreArr[j][i] = scoreArr[i][j];
            }
        }
        System.out.println("打印倒置后的评分矩阵：");
        for (int i = 0; i < invertScoreArr.length; i++) {
            for (int j = 0; j < invertScoreArr[i].length; j++) {
                System.out.print(String.format("%.2f", invertScoreArr[i][j]) + "\t");
            }
            System.out.println();
        }
        for (int i = 0; i < recommendScoreArr.length; i++) {
            for (int j = 0; j < recommendScoreArr[i].length; j++) {
                double[] arr1 = similarScoreArr[i];
                double[] arr2 = invertScoreArr[j];
                double recommendScore = 0d;
                for (int k = 0; k < arr1.length; k++) {
                    recommendScore += arr1[k] * arr2[k];
                }
                recommendScoreArr[i][j] = recommendScore;
            }
        }
        System.out.println("打印推荐矩阵：");
        for (int i = 0; i < recommendScoreArr.length; i++) {
            for (int j = 0; j < recommendScoreArr[i].length; j++) {
                System.out.print(String.format("%.2f", recommendScoreArr[i][j]) + "\t");
            }
            System.out.println();
        }
        // 这里得到的矩阵实际上就是每个用户对每个物品的预测评分，按照这个预测评分的高低排序把前10个进行推荐就可以了
        // 首先要根据传入的userId找出想要推荐的那个用户的那一行数据
        int index = 0;
        for (int i = 0; i < userList.size(); i++) {
            if (userList.get(i).getId().equals(Long.valueOf(userId))) {
                index = i;
                break;
            }
        }
        double[] arr = recommendScoreArr[index];
        List<ItemScoreDto> itemScoreDtoList = new ArrayList<>();
        for (int i = 0; i < itemList.size(); i++) {
            itemScoreDtoList.add(new ItemScoreDto(arr[i], itemList.get(i).getId()));
        }
        // 按预测分数从高到低排序
        itemScoreDtoList.sort((o1, o2) -> o2.getRecommendScore().compareTo(o1.getRecommendScore()));
        // 默认取前10个作为推荐项
        if (itemScoreDtoList.size() > 6) {
            itemScoreDtoList = itemScoreDtoList.subList(0, 6);
        }
        return itemScoreDtoList.stream().map(ItemScoreDto::getItemId).collect(Collectors.toList());
    }

    public static class ItemScoreDto {
        private Double recommendScore;
        private Long itemId;

        public ItemScoreDto() {
        }

        public ItemScoreDto(Double recommendScore, Long itemId) {
            this.recommendScore = recommendScore;
            this.itemId = itemId;
        }

        public Double getRecommendScore() {
            return recommendScore;
        }

        public void setRecommendScore(Double recommendScore) {
            this.recommendScore = recommendScore;
        }

        public Long getItemId() {
            return itemId;
        }

        public void setItemId(Long itemId) {
            this.itemId = itemId;
        }
    }

    static class ScoreDto {
        public ScoreDto() {
        }

        public ScoreDto(String userId, String itemId, Double score) {
            this.userId = userId;
            this.itemId = itemId;
            this.score = score;
        }

        private String userId;
        private String itemId;
        private Double score;

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getItemId() {
            return itemId;
        }

        public void setItemId(String itemId) {
            this.itemId = itemId;
        }

        public Double getScore() {
            return score;
        }

        public void setScore(Double score) {
            this.score = score;
        }
    }



}
