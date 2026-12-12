package com.example.utilclient;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;

/**
 * Simple Voice Chat eklentisi (mod yüklüyse oyun bunu kendisi bulur): kimin konuştuğunu, ne kadar yüksek
 * konuştuğunu ve fısıldayıp fısıldamadığını VoiceHud'a bildirir. Yakındaki oyuncular (EntitySound) ve
 * grup konuşmaları (StaticSound) dahil. Simple Voice Chat yüklü değilse bu sınıf hiç yüklenmez.
 */
public class VoiceChatPlugin implements VoicechatPlugin {
	@Override
	public String getPluginId() {
		return UtilClient.MOD_ID;
	}

	@Override
	public void registerEvents(EventRegistration registration) {
		registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class,
			e -> VoiceHud.heard(e.getEntityId(), e.getRawAudio(), e.isWhispering()));
		registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class,
			e -> VoiceHud.heard(e.getId(), e.getRawAudio(), false));
		registration.registerEvent(ClientSoundEvent.class,
			e -> VoiceHud.selfSpoke(e.getRawAudio(), e.isWhispering()));
	}
}
