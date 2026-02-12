package com.example.arinterior.models;

public class FurnitureObject {

    public String modelName;
    public float posX, posY, posZ;
    public float scaleX, scaleY, scaleZ;

    public FurnitureObject(String modelName,
                           float posX, float posY, float posZ,
                           float scaleX, float scaleY, float scaleZ) {

        this.modelName = modelName;
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.scaleZ = scaleZ;
    }
}
