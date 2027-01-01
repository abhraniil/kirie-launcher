# Weather coverage fixture

The 200 rows come from the highest-population records in the [GeoNames city dataset](https://download.geonames.org/export/dump/cities15000.zip), ordered by population and then GeoNames ID. The ranking uses GeoNames place populations.

For each city, the fixture records the January 1, 2027 UTC response from [MET Norway Locationforecast](https://api.met.no/weatherapi/locationforecast/2.0/documentation) at the rounded coordinates Kirie requests. The snapshots retain the forecast times, temperatures, condition symbols, and precipitation probabilities used by Kirie. The widget regression test replays all 200 responses offline.

City data is adapted from [GeoNames](https://www.geonames.org/export). Forecast data is adapted from [MET Norway](https://api.met.no/doc/License). Both use the [CC BY 4.0 license](https://creativecommons.org/licenses/by/4.0/).
