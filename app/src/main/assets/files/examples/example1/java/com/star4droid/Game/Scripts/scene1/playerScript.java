package com.star4droid.Game.Scripts.scene1;

import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.Utils.ItemScript;
import com.star4droid.template.Items.*;

public class playerScript extends ItemScript {
/*
    Hi coder... :)
    the engine still in it's beta and you may face so many bugs,
    so please contact us without hesitation...
*/
    public void onClick(){
        
    }
    public void onTouchStart(InputEvent event){
        
    }
    public void onTouchEnd(InputEvent event){
        
    }
    public void onBodyCreated(){
        
    }
    public void onBodyUpdate(){
        
    }
    public void onCollisionBegin(PlayerItem other){
        if(other.getName().contains("arrow")){
            playerItem.setTint("#FF1C1CFF");
            // up arrow (not turned): fall up; down arrow (turned): fall down. Strong gravity: the scene is big in physics units
            body.setGravityScale(other.getBody().getAngle()==0 ? -8 : 8);
        } else if(other.getName().contains("goal")){
            // the end of the course
            getStage().findItem("winText").getActor().setVisible(true);
            body.setLinearVelocity(0, 0);
        } else if(other.getName().contains("thorn")){
            // not destroyBody here: the world is in the middle of a step (it crashes); open the lose scene after it
            com.badlogic.gdx.Gdx.app.postRunnable(new Runnable() {
                public void run() {
                    getStage().openScene("LoseScene");
                    getStage().finish();
                }
            });
        }
        //findItem("txt").setItemText("name : "+other.getName().contains("arrow")+", angle : "+other.getBody().getAngle());
    }
    public void onCollisionEnd(PlayerItem other){
        playerItem.setTint("#FFFFFF");
    }
    
}