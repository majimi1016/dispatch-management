package com.example.dispatch;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class DispatchLine {

    // ↓ 追加:行ごとの運送会社
    @NotNull(message = "運送会社を選んでください")
    private Company company;

    @NotNull(message = "車格を選んでください")
    private VehicleSize vehicleSize;

    @NotNull(message = "台数を入力してください")
    @Min(value = 1, message = "台数は1以上で入力してください")
    private Integer quantity;

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public VehicleSize getVehicleSize() { return vehicleSize; }
    public void setVehicleSize(VehicleSize vehicleSize) { this.vehicleSize = vehicleSize; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}