package com.novamens.kbee.content.webapi.controller;

import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;

import com.novamens.beans.BeansService;
import com.novamens.content.user.UserDevice;
import com.novamens.content.user.UserService;
import com.novamens.dom.Domain;
import com.novamens.dom.ObjectState;
import com.novamens.kbee.content.webapi.handler.DeviceUpdateHandler;
import com.novamens.kbee.content.webapi.handler.RequestHandler;
import com.novamens.security.User;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;

import kbee.api.model.ApiFile;
import kbee.api.model.IDevice;
import kbee.api.service.ApiError;
import kbee.api.service.ApiException;

public class ApiBaseController {

    private Set<String> notHandledAppliactions = new HashSet<String>();
    private Set<String> notHandledClass = new HashSet<String>();
    
    protected RequestHandler getHandler(String handlername) {
        return (RequestHandler) ServiceLocator.getService(BeansService.class).getBean(handlername + "-handler");
    }

    protected RequestHandler getHandler(ApiFile file, String handlername) {
        RequestHandler handler = null;
        if (file.getApplication() != null && file.getClassName() != null) {
            String classhandler = file.getApplication() + "-" + file.getClassName().toLowerCase() + "-" + handlername + "-handler";
            if (!notHandledClass.contains(classhandler)) {
                try {
                    handler = (RequestHandler) ServiceLocator.getService(BeansService.class).getBean(classhandler);
                } catch (Exception e) {
                }
                if (handler == null) {
                    notHandledClass.add(classhandler);
                }
            }
        }
        if (handler == null && file.getApplication() != null && !notHandledAppliactions.contains(file.getApplication())) {
            try {
                handler = (RequestHandler) ServiceLocator.getService(BeansService.class).getBean(file.getApplication() + "-" + handlername + "-handler");
            } catch (Exception e) {
            }
            if (handler == null) {
                notHandledAppliactions.add(file.getApplication());
            }
        }
        if (handler == null) {
            handler = (RequestHandler) ServiceLocator.getService(BeansService.class).getBean(handlername + "-handler");
        }
        return handler;
    }
    
    protected void checkOrAddDevice(IDevice idevice) {
	    	checkDevice(idevice, true);
	    }
	 
	 protected void checkDevice(String deviceId) {
    	UserDevice device = getDevice(deviceId);
    	if (device == null) {
    		if (getDomain().getSecurityLevel()>1) {
    			throw new ApiException(HttpStatus.FORBIDDEN, ApiError.DEVICE_NOT_REGISTERED);
    		}
    	}	
    	else {
    		if (!ObjectState.ENABLED.equals(device.getState())) {
    			throw new ApiException(HttpStatus.FORBIDDEN, ApiError.DEVICE_NOT_REGISTERED);
    		}
    	}
    }
    
    protected void checkDevice(IDevice idevice, boolean addIfNotExist) {
    	UserDevice device = getDevice(idevice.getId());
    	if (device == null) {
    		if (getDomain().getSecurityLevel()>1) {
    			throw new ApiException(HttpStatus.FORBIDDEN, ApiError.DEVICE_NOT_REGISTERED);
    		}
    		else {
    			if (addIfNotExist) {
    				((DeviceUpdateHandler) getHandler("device-add")).add(idevice);
    			}
    		}
    	}
    	else {
    		if (!ObjectState.ENABLED.equals(device.getState())) {
    			throw new ApiException(HttpStatus.FORBIDDEN, ApiError.DEVICE_NOT_REGISTERED);
    		}
    	}
    }

    protected UserDevice getDevice(String deviceId) {
        for (UserDevice device : ServiceLocator.getService(UserService.class).getSessionUserProfile().getDevices()) {
        	if (device.getDeviceId().equals(deviceId)) {
        		return device;
        	}
        }
        return null;
    }
    
    protected Domain getDomain() {
        return ServiceLocator.getService(UserService.class).getDomain();
    }

    protected User getUser() {
        return ServiceLocator
        	.getService(SecurityService.class)
        	.getSessionUser();
    }
}
