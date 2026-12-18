package com.clinicq.dto;

public class CompleteAppointmentRequest {
  private Object serviceFee;
  private String discountCode;

  public Object getServiceFee() {
    return serviceFee;
  }

  public void setServiceFee(Object serviceFee) {
    this.serviceFee = serviceFee;
  }

  public String getDiscountCode() {
    return discountCode;
  }

  public void setDiscountCode(String discountCode) {
    this.discountCode = discountCode;
  }
}
