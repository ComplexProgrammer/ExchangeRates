package exchangerates.complexprogrammer.uz.services;

import exchangerates.complexprogrammer.uz.models.MessagesData;
import exchangerates.complexprogrammer.uz.models.ResponseData;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface ApiInterface {
    @GET("GetExchangeRates/")
    Call<ResponseData> GetExchangeRates();

    @GET("api/mobile/xabarlar/?app=exchangerates")
    Call<MessagesData> getMessages(@Query("lang") String lang);
}
