package com.philco.dynbar.weather;

/**
 * Cidade brasileira pre-cadastrada para o clima (Open-Meteo). Joinville (indice
 * 0) e o padrao da TV. Coordenadas fixas: sem geocoding, sem permissao de
 * localizacao.
 *
 * {@code label} vem pre-computada ("Nome — UF") para o desenho da lista de
 * cidades nao concatenar strings por frame.
 */
public final class City {

    public final String name;
    public final String state;
    public final double lat;
    public final double lon;
    public final String label;

    private City(String name, String state, double lat, double lon) {
        this.name = name;
        this.state = state;
        this.lat = lat;
        this.lon = lon;
        this.label = name + " — " + state;
    }

    public static final City[] CITIES = {
            new City("Joinville", "SC", -26.3044, -48.8487),
            new City("Florianópolis", "SC", -27.5969, -48.5495),
            new City("Curitiba", "PR", -25.4284, -49.2733),
            new City("São Paulo", "SP", -23.5505, -46.6333),
            new City("Rio de Janeiro", "RJ", -22.9068, -43.1729),
            new City("Belo Horizonte", "MG", -19.9167, -43.9345),
            new City("Vitória", "ES", -20.3155, -40.3128),
            new City("Porto Alegre", "RS", -30.0346, -51.2177),
            new City("Campinas", "SP", -22.9056, -47.0608),
            new City("Santos", "SP", -23.9608, -46.3336),
            new City("Brasília", "DF", -15.7939, -47.8828),
            new City("Goiânia", "GO", -16.6869, -49.2648),
            new City("Cuiabá", "MT", -15.6014, -56.0979),
            new City("Campo Grande", "MS", -20.4697, -54.6201),
            new City("Salvador", "BA", -12.9777, -38.5016),
            new City("Recife", "PE", -8.0476, -34.8770),
            new City("Natal", "RN", -5.7945, -35.2120),
            new City("João Pessoa", "PB", -7.1195, -34.8450),
            new City("Maceió", "AL", -9.6658, -35.7353),
            new City("Aracaju", "SE", -10.9472, -37.0731),
            new City("Fortaleza", "CE", -3.7319, -38.5267),
            new City("São Luís", "MA", -2.5307, -44.3068),
            new City("Teresina", "PI", -5.0892, -42.8019),
            new City("Belém", "PA", -1.4558, -48.4902),
            new City("Macapá", "AP", 0.0349, -51.0694),
            new City("Manaus", "AM", -3.1190, -60.0217),
            new City("Palmas", "TO", -10.2491, -48.3243),
            new City("Porto Velho", "RO", -8.7612, -63.9004),
            new City("Rio Branco", "AC", -9.9754, -67.8249),
            new City("Boa Vista", "RR", 2.8235, -60.6758),
    };

    /** Índice clampado a CITIES — evita ArrayOutOfBounds em prefs antigas. */
    public static City safe(int index) {
        return CITIES[Math.max(0, Math.min(CITIES.length - 1, index))];
    }
}
