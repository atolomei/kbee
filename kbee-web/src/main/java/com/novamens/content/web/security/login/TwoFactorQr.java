package com.novamens.content.web.security.login;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.novamens.kbee.security.twofactor.Totp;
import com.novamens.service.BrandingService;
import com.novamens.service.ServiceLocator;

/** QR code that links an authenticator app to a user */
public final class TwoFactorQr {

	private TwoFactorQr() {
	}

	/** Inline SVG: the Content-Security-Policy of some clients does not allow data: images */
	public static String svg(String username, String secret) {
		String issuer = ServiceLocator.getService(BrandingService.class).getProductTabTitle();
		String uri = Totp.uri(issuer == null || issuer.isBlank() ? "kbee" : issuer, username, secret);
		try {
			BitMatrix matrix = new QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, 0, 0);
			StringBuilder path = new StringBuilder();
			for (int y = 0; y < matrix.getHeight(); y++)
				for (int x = 0; x < matrix.getWidth(); x++)
					if (matrix.get(x, y))
						path.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
			return "<svg xmlns=\"http://www.w3.org/2000/svg\" role=\"img\" aria-label=\"QR\" width=\"220\" height=\"220\" viewBox=\"0 0 "
					+ matrix.getWidth() + " " + matrix.getHeight() + "\" shape-rendering=\"crispEdges\">"
					+ "<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/><path fill=\"#000\" d=\"" + path + "\"/></svg>";
		}
		catch (WriterException e) {
			throw new IllegalStateException("Cannot create the QR code", e);
		}
	}

	/** The secret in groups of four characters, to type it */
	public static String readable(String secret) {
		return secret.replaceAll("(.{4})(?=.)", "$1 ");
	}
}
