package com.pes.travelexplorer.data.remote.currency

import com.pes.travelexplorer.data.model.FrankfurterV2RateResponse
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface FrankfurterApi {

    @GET("v2/currencies")
    suspend fun getCurrencies(): Map<String, String>

    @GET("v2/rate/{base}/{quote}")
    suspend fun getRate(
        @Path("base") base: String,
        @Path("quote") quote: String
    ): FrankfurterV2RateResponse

    @GET("v2/rate/{base}/{quote}/{date}")
    suspend fun getHistoricalRate(
        @Path("base") base: String,
        @Path("quote") quote: String,
        @Path("date") date: String
    ): FrankfurterV2RateResponse

    @GET("v2/rates")
    suspend fun getRates(
        @Query("base") base: String,
        @Query("quotes") quotes: String? = null
    ): FrankfurterV2RateResponse

    companion object {
        private const val BASE_URL = "https://api.frankfurter.dev/"

        val instance: FrankfurterApi by lazy {
            Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(FrankfurterApi::class.java)
        }
    }
}
