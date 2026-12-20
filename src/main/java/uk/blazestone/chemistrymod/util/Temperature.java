package uk.blazestone.chemistrymod.util;

public class Temperature {
	public static float celsiusToKelvin(float celsius) {
		return celsius + 273.15f;
	}

	public static float kelvinToCelsius(float kelvin) {
		return kelvin - 273.15f;
	}
}
