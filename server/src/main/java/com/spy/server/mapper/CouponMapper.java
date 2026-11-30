package com.spy.server.mapper;

import com.spy.server.model.domain.Coupon;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
* @author OUC
* @description 针对表【coupon(优惠券表（券模板）)】的数据库操作Mapper
* @createDate 2026-03-22 13:49:36
* @Entity generator.domain.Coupon
*/
public interface CouponMapper extends BaseMapper<Coupon> {

    @Update("update coupon set stock = stock - 1 where id = #{couponId} and stock > 0 and isDelete = 0")
    int deductStock(@Param("couponId") Long couponId);
}




